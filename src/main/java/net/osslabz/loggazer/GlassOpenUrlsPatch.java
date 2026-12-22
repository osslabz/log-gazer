package net.osslabz.loggazer;

import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_BYTE;
import static java.lang.foreign.ValueLayout.JAVA_LONG;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;

// Since JavaFX 25 glass's application:openURLs: swallows Finder's opens (https://bugs.openjdk.org/browse/JDK-8354631).
final class GlassOpenUrlsPatch {

    private static final FunctionDescriptor OPEN_URLS = FunctionDescriptor.ofVoid(ADDRESS, ADDRESS, ADDRESS, ADDRESS);

    private static MemorySegment patchedOpenUrls = MemorySegment.NULL;

    private GlassOpenUrlsPatch() {}

    // invokeExact declares Throwable, and a failed patch must not keep the app from starting
    @SuppressWarnings("PMD.AvoidCatchingGenericException")
    static synchronized void install() {
        if (!System.getProperty("os.name", "").startsWith("Mac")) {
            return;
        }
        try {
            MemorySegment glassApplication = ObjCRuntime.objcClass("GlassApplication");
            if (glassApplication.equals(MemorySegment.NULL)) {
                return;
            }
            MemorySegment openUrls = ObjCRuntime.instanceMethod(glassApplication, "application:openURLs:");
            // glass before JavaFX 25 has no openURLs:, so AppKit calls its openFiles: directly
            if (openUrls.equals(MemorySegment.NULL)) {
                return;
            }
            // the patch calls openFiles:, and a selector glass lacks would raise an ObjC exception no Java catch can
            // stop
            if (ObjCRuntime.instanceMethod(glassApplication, "application:openFiles:")
                    .equals(MemorySegment.NULL)) {
                return;
            }
            MemorySegment currentOpenUrls = ObjCRuntime.implementation(openUrls);
            if (currentOpenUrls.equals(patchedOpenUrls)) {
                return;
            }
            MethodHandle routeOpenUrls = MethodHandles.lookup()
                    .findStatic(
                            GlassOpenUrlsPatch.class,
                            "openUrls",
                            OPEN_URLS.toMethodType().insertParameterTypes(0, MethodHandle.class));
            // bound into the stub, so the AppKit thread sees the original without a shared field
            patchedOpenUrls = ObjCRuntime.newImplementation(
                    MethodHandles.insertArguments(
                            routeOpenUrls, 0, ObjCRuntime.callableImplementation(currentOpenUrls, OPEN_URLS)),
                    OPEN_URLS);
            ObjCRuntime.setImplementation(openUrls, patchedOpenUrls);
        } catch (Throwable e) {
            LogGazerApp.log.warn("Could not route Finder's open requests to the app", e);
        }
    }

    // not private: Error Prone's UnusedMethod cannot see the lookup by name
    // an exception escaping an upcall kills the process
    @SuppressWarnings("PMD.AvoidCatchingGenericException")
    static void openUrls(
            MethodHandle originalOpenUrls,
            MemorySegment self,
            MemorySegment cmd,
            MemorySegment app,
            MemorySegment urls) {
        try {
            MemorySegment paths = ObjCRuntime.sendForObject(ObjCRuntime.objcClass("NSMutableArray"), "array");
            MemorySegment otherUrls = ObjCRuntime.sendForObject(ObjCRuntime.objcClass("NSMutableArray"), "array");
            long count = ObjCRuntime.sendForLong(urls, "count");
            for (long i = 0; i < count; i++) {
                MemorySegment url = ObjCRuntime.sendForObject(urls, "objectAtIndex:", i);
                if (ObjCRuntime.sendForBool(url, "isFileURL")) {
                    // a file-reference URL whose file is gone has no path, and addObject: raises on nil
                    MemorySegment path = ObjCRuntime.sendForObject(url, "path");
                    if (!path.equals(MemorySegment.NULL)) {
                        ObjCRuntime.send(paths, "addObject:", path);
                    }
                } else {
                    ObjCRuntime.send(otherUrls, "addObject:", url);
                }
            }
            if (ObjCRuntime.sendForLong(paths, "count") > 0) {
                ObjCRuntime.send(self, "application:openFiles:", app, paths);
            }
            if (ObjCRuntime.sendForLong(otherUrls, "count") > 0) {
                originalOpenUrls.invokeExact(self, cmd, app, otherUrls);
            }
        } catch (Throwable e) {
            LogGazerApp.log.error("Could not open what Finder handed over", e);
        }
    }

    static final class ObjCRuntime {

        private static final Linker LINKER = Linker.nativeLinker();

        private static final SymbolLookup LIBOBJC =
                SymbolLookup.libraryLookup("/usr/lib/libobjc.A.dylib", Arena.global());

        private static final MethodHandle GET_CLASS =
                function("objc_getClass", FunctionDescriptor.of(ADDRESS, ADDRESS));

        private static final MethodHandle REGISTER_SELECTOR =
                function("sel_registerName", FunctionDescriptor.of(ADDRESS, ADDRESS));

        private static final MethodHandle GET_INSTANCE_METHOD =
                function("class_getInstanceMethod", FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS));

        private static final MethodHandle GET_IMPLEMENTATION =
                function("method_getImplementation", FunctionDescriptor.of(ADDRESS, ADDRESS));

        // install() reads the previous IMP before the swap, so the one this returns is not needed
        private static final MethodHandle SET_IMPLEMENTATION = MethodHandles.dropReturn(
                function("method_setImplementation", FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS)));

        private static final MethodHandle SEND_FOR_OBJECT =
                messageSend(FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS));

        private static final MethodHandle SEND_WITH_INDEX_FOR_OBJECT =
                messageSend(FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS, JAVA_LONG));

        private static final MethodHandle SEND_FOR_LONG =
                messageSend(FunctionDescriptor.of(JAVA_LONG, ADDRESS, ADDRESS));

        // BOOL is bool on arm64 but signed char on x86_64, and a byte reads both
        private static final MethodHandle SEND_FOR_BOOL =
                messageSend(FunctionDescriptor.of(JAVA_BYTE, ADDRESS, ADDRESS));

        private static final MethodHandle SEND_WITH_OBJECT =
                messageSend(FunctionDescriptor.ofVoid(ADDRESS, ADDRESS, ADDRESS));

        private static final MethodHandle SEND_WITH_TWO_OBJECTS =
                messageSend(FunctionDescriptor.ofVoid(ADDRESS, ADDRESS, ADDRESS, ADDRESS));

        private ObjCRuntime() {}

        // objc_msgSend takes the exact signature of the method it reaches, never a variadic one
        static MethodHandle messageSend(FunctionDescriptor signature) {
            return LINKER.downcallHandle(LIBOBJC.findOrThrow("objc_msgSend"), signature);
        }

        static MemorySegment objcClass(String name) throws Throwable {
            try (Arena arena = Arena.ofConfined()) {
                return (MemorySegment) GET_CLASS.invokeExact(arena.allocateFrom(name));
            }
        }

        static MemorySegment selector(String name) throws Throwable {
            try (Arena arena = Arena.ofConfined()) {
                return (MemorySegment) REGISTER_SELECTOR.invokeExact(arena.allocateFrom(name));
            }
        }

        static MemorySegment instanceMethod(MemorySegment objcClass, String selector) throws Throwable {
            return (MemorySegment) GET_INSTANCE_METHOD.invokeExact(objcClass, selector(selector));
        }

        static MemorySegment implementation(MemorySegment method) throws Throwable {
            return (MemorySegment) GET_IMPLEMENTATION.invokeExact(method);
        }

        static void setImplementation(MemorySegment method, MemorySegment implementation) throws Throwable {
            SET_IMPLEMENTATION.invokeExact(method, implementation);
        }

        static MethodHandle callableImplementation(MemorySegment implementation, FunctionDescriptor signature) {
            return LINKER.downcallHandle(implementation, signature);
        }

        // the global arena keeps the stub alive as long as the class that calls it
        static MemorySegment newImplementation(MethodHandle target, FunctionDescriptor signature) {
            return LINKER.upcallStub(target, signature, Arena.global());
        }

        static MemorySegment sendForObject(MemorySegment receiver, String selector) throws Throwable {
            return (MemorySegment) SEND_FOR_OBJECT.invokeExact(receiver, selector(selector));
        }

        static MemorySegment sendForObject(MemorySegment receiver, String selector, long index) throws Throwable {
            return (MemorySegment) SEND_WITH_INDEX_FOR_OBJECT.invokeExact(receiver, selector(selector), index);
        }

        static long sendForLong(MemorySegment receiver, String selector) throws Throwable {
            return (long) SEND_FOR_LONG.invokeExact(receiver, selector(selector));
        }

        static boolean sendForBool(MemorySegment receiver, String selector) throws Throwable {
            return (byte) SEND_FOR_BOOL.invokeExact(receiver, selector(selector)) != 0;
        }

        static void send(MemorySegment receiver, String selector, MemorySegment argument) throws Throwable {
            SEND_WITH_OBJECT.invokeExact(receiver, selector(selector), argument);
        }

        static void send(MemorySegment receiver, String selector, MemorySegment first, MemorySegment second)
                throws Throwable {
            SEND_WITH_TWO_OBJECTS.invokeExact(receiver, selector(selector), first, second);
        }

        private static MethodHandle function(String name, FunctionDescriptor signature) {
            return LINKER.downcallHandle(LIBOBJC.findOrThrow(name), signature);
        }
    }
}
