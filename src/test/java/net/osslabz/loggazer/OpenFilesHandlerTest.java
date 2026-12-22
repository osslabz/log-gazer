package net.osslabz.loggazer;

import static net.osslabz.loggazer.FxTestUtils.callOnFxThread;
import static net.osslabz.loggazer.FxTestUtils.runOnFxThread;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.glass.ui.Application;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OpenFilesHandlerTest {

    private Application.EventHandler originalHandler;

    private RecordingHandler recorder;

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        FxTestUtils.startToolkit();
    }

    @BeforeEach
    void installRecorder() throws Exception {
        this.recorder = new RecordingHandler();
        this.originalHandler = callOnFxThread(() -> {
            Application.EventHandler original = Application.GetApplication().getEventHandler();
            Application.GetApplication().setEventHandler(this.recorder);
            return original;
        });
    }

    @AfterEach
    void restoreOriginalHandler() throws Exception {
        FxTestUtils.restoreEventHandler(this.originalHandler);
    }

    @Test
    void overridesEveryCallback() {
        Set<String> inherited = publicCallbacks(Application.EventHandler.class);
        Set<String> overridden = publicCallbacks(OpenFilesHandler.class);

        assertTrue(overridden.containsAll(inherited), "not overridden: " + difference(inherited, overridden));
    }

    @Test
    void forwardsOtherCallbacksToPreviousHandler() throws Exception {
        runOnFxThread(() -> OpenFilesHandler.install(paths -> {}));

        runOnFxThread(() -> {
            Application.EventHandler handler = Application.GetApplication().getEventHandler();
            handler.handleQuitAction(Application.GetApplication(), 0);
            handler.handlePreferencesChanged(Map.of());
        });

        assertEquals(List.of("quit", "preferences"), this.recorder.calls);
    }

    @Test
    void secondInstallReplacesFirst() throws Exception {
        List<List<String>> first = new ArrayList<>();
        List<List<String>> second = new ArrayList<>();
        runOnFxThread(() -> {
            OpenFilesHandler.install(first::add);
            OpenFilesHandler.install(second::add);
        });

        runOnFxThread(() -> {
            Application.EventHandler handler = Application.GetApplication().getEventHandler();
            handler.handleOpenFilesAction(Application.GetApplication(), 0, new String[] {"a.log"});
            handler.handleQuitAction(Application.GetApplication(), 0);
        });

        assertEquals(List.of(), first);
        assertEquals(List.of(List.of("a.log")), second);
        assertEquals(List.of("quit"), this.recorder.calls);
    }

    @Test
    void skipsEachProcessArgumentOnceAndOpensTheRest() throws Exception {
        List<List<String>> opened = new ArrayList<>();
        runOnFxThread(() -> {
            OpenFilesHandler.install(opened::add, List.of("a.log"));
            // glass replays its launch files into the new handler
            opened.clear();
        });

        runOnFxThread(() -> {
            Application glass = Application.GetApplication();
            glass.getEventHandler().handleOpenFilesAction(glass, 0, new String[] {"a.log", "b.log"});
            glass.getEventHandler().handleOpenFilesAction(glass, 0, new String[] {"a.log"});
        });

        assertEquals(List.of(List.of("b.log"), List.of("a.log")), opened);
    }

    private static Set<String> publicCallbacks(Class<?> type) {
        return Arrays.stream(type.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .map(OpenFilesHandlerTest::signature)
                .collect(Collectors.toSet());
    }

    private static String signature(Method method) {
        return method.getName() + Arrays.toString(method.getParameterTypes());
    }

    private static Set<String> difference(Set<String> all, Set<String> some) {
        Set<String> rest = new TreeSet<>(all);
        rest.removeAll(some);
        return rest;
    }

    private static final class RecordingHandler extends Application.EventHandler {

        final List<String> calls = new ArrayList<>();

        @Override
        public void handleQuitAction(Application app, long time) {
            this.calls.add("quit");
        }

        @Override
        public void handlePreferencesChanged(Map<String, Object> preferences) {
            this.calls.add("preferences");
        }
    }
}
