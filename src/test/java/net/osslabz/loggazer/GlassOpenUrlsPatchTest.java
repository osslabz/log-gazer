package net.osslabz.loggazer;

import static java.lang.foreign.ValueLayout.ADDRESS;
import static net.osslabz.loggazer.FxTestUtils.callOnFxThread;
import static net.osslabz.loggazer.FxTestUtils.runOnFxThread;
import static net.osslabz.loggazer.GlassOpenUrlsPatch.ObjCRuntime.implementation;
import static net.osslabz.loggazer.GlassOpenUrlsPatch.ObjCRuntime.instanceMethod;
import static net.osslabz.loggazer.GlassOpenUrlsPatch.ObjCRuntime.messageSend;
import static net.osslabz.loggazer.GlassOpenUrlsPatch.ObjCRuntime.objcClass;
import static net.osslabz.loggazer.GlassOpenUrlsPatch.ObjCRuntime.selector;
import static net.osslabz.loggazer.GlassOpenUrlsPatch.ObjCRuntime.send;
import static net.osslabz.loggazer.GlassOpenUrlsPatch.ObjCRuntime.sendForObject;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.sun.glass.ui.Application;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.MemorySegment;
import java.lang.invoke.MethodHandle;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GlassOpenUrlsPatchTest {

    private static MethodHandle sendWithArgumentForObjectHandle;

    @TempDir
    Path tempDir;

    private final List<List<String>> opened = new ArrayList<>();

    private Application.EventHandler originalHandler;

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        assumeTrue(System.getProperty("os.name", "").startsWith("Mac"));
        FxTestUtils.startToolkit();
        sendWithArgumentForObjectHandle = messageSend(FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS, ADDRESS));
    }

    @BeforeEach
    void installRecorder() throws Exception {
        this.originalHandler = callOnFxThread(() -> {
            Application.EventHandler original = Application.GetApplication().getEventHandler();
            OpenFilesHandler.install(this.opened::add);
            return original;
        });
    }

    @AfterEach
    void restoreOriginalHandler() throws Exception {
        FxTestUtils.restoreEventHandler(this.originalHandler);
    }

    @Test
    void fileUrlReachesOpenFiles() throws Exception {
        String path = this.tempDir.resolve("my app.log").toString();
        GlassOpenUrlsPatch.install();

        sendOpenUrlsToAppDelegate("fileURLWithPath:", path);

        assertEquals(List.of(List.of(path)), this.opened);
    }

    @Test
    void nonFileUrlIsNotOpened() throws Exception {
        GlassOpenUrlsPatch.install();

        sendOpenUrlsToAppDelegate("URLWithString:", "https://example.org/x.log");

        assertEquals(List.of(), this.opened);
    }

    @Test
    void secondInstallKeepsOneRoute() throws Throwable {
        String path = this.tempDir.resolve("app.log").toString();
        GlassOpenUrlsPatch.install();
        MemorySegment patchedOpenUrls = openUrlsImplementation();

        GlassOpenUrlsPatch.install();
        sendOpenUrlsToAppDelegate("fileURLWithPath:", path);

        assertEquals(patchedOpenUrls, openUrlsImplementation());
        assertEquals(List.of(List.of(path)), this.opened);
    }

    @Test
    void fileUrlWithoutPathIsSkipped() throws Exception {
        String path = this.tempDir.resolve("gone.log").toString();
        Files.writeString(Path.of(path), "x");
        GlassOpenUrlsPatch.install();

        sendOpenUrlsToAppDelegate("fileURLWithPath:", path, url -> {
            MemorySegment reference = sendForObject(url, "fileReferenceURL");
            Files.delete(Path.of(path));
            return reference;
        });

        assertEquals(List.of(), this.opened);
    }

    private static MemorySegment openUrlsImplementation() throws Throwable {
        return implementation(instanceMethod(objcClass("GlassApplication"), "application:openURLs:"));
    }

    private static void sendOpenUrlsToAppDelegate(String urlFactory, String urlText) throws Exception {
        sendOpenUrlsToAppDelegate(urlFactory, urlText, url -> url);
    }

    private static void sendOpenUrlsToAppDelegate(String urlFactory, String urlText, UrlTransformation transformation)
            throws Exception {
        runOnFxThread(() -> {
            try (Arena arena = Arena.ofConfined()) {
                MemorySegment text = sendWithArgumentForObject(
                        objcClass("NSString"), "stringWithUTF8String:", arena.allocateFrom(urlText));
                MemorySegment url =
                        transformation.apply(sendWithArgumentForObject(objcClass("NSURL"), urlFactory, text));
                MemorySegment urls = sendWithArgumentForObject(objcClass("NSArray"), "arrayWithObject:", url);
                MemorySegment app = sendForObject(objcClass("NSApplication"), "sharedApplication");
                send(sendForObject(app, "delegate"), "application:openURLs:", app, urls);
            } catch (Throwable t) {
                throw new IllegalStateException(t);
            }
        });
    }

    @FunctionalInterface
    private interface UrlTransformation {
        MemorySegment apply(MemorySegment url) throws Throwable;
    }

    private static MemorySegment sendWithArgumentForObject(
            MemorySegment receiver, String selector, MemorySegment argument) throws Throwable {
        return (MemorySegment) sendWithArgumentForObjectHandle.invokeExact(receiver, selector(selector), argument);
    }
}
