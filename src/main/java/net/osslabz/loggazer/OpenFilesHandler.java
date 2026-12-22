package net.osslabz.loggazer;

import com.sun.glass.ui.Application;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

// Wraps the handler QuantumToolkit installed, which runs quit and preferences changes, so only open-files is ours.
final class OpenFilesHandler extends Application.EventHandler {

    private final Application.EventHandler previous;

    private final Consumer<List<String>> openFiles;

    private final List<String> unreportedArguments;

    private OpenFilesHandler(
            Application.EventHandler previous, Consumer<List<String>> openFiles, List<String> processArguments) {
        this.previous = previous;
        this.openFiles = openFiles;
        this.unreportedArguments = new ArrayList<>(processArguments);
    }

    /** Must be called on the FX thread. */
    static void install(Consumer<List<String>> openFiles) {
        install(
                openFiles,
                ProcessHandle.current().info().arguments().map(List::of).orElse(List.of()));
    }

    static void install(Consumer<List<String>> openFiles, List<String> processArguments) {
        Application application = Application.GetApplication();
        Application.EventHandler current = application.getEventHandler();
        Application.EventHandler previous =
                current instanceof OpenFilesHandler installed ? installed.previous : current;
        application.setEventHandler(new OpenFilesHandler(previous, openFiles, processArguments));
    }

    @Override
    public void handleWillFinishLaunchingAction(Application app, long time) {
        this.previous.handleWillFinishLaunchingAction(app, time);
    }

    @Override
    public void handleDidFinishLaunchingAction(Application app, long time) {
        this.previous.handleDidFinishLaunchingAction(app, time);
    }

    @Override
    public void handleWillBecomeActiveAction(Application app, long time) {
        this.previous.handleWillBecomeActiveAction(app, time);
    }

    @Override
    public void handleDidBecomeActiveAction(Application app, long time) {
        this.previous.handleDidBecomeActiveAction(app, time);
    }

    @Override
    public void handleWillResignActiveAction(Application app, long time) {
        this.previous.handleWillResignActiveAction(app, time);
    }

    @Override
    public void handleDidResignActiveAction(Application app, long time) {
        this.previous.handleDidResignActiveAction(app, time);
    }

    @Override
    public void handleDidReceiveMemoryWarning(Application app, long time) {
        this.previous.handleDidReceiveMemoryWarning(app, time);
    }

    @Override
    public void handleWillHideAction(Application app, long time) {
        this.previous.handleWillHideAction(app, time);
    }

    @Override
    public void handleDidHideAction(Application app, long time) {
        this.previous.handleDidHideAction(app, time);
    }

    @Override
    public void handleWillUnhideAction(Application app, long time) {
        this.previous.handleWillUnhideAction(app, time);
    }

    @Override
    public void handleDidUnhideAction(Application app, long time) {
        this.previous.handleDidUnhideAction(app, time);
    }

    @Override
    public void handleQuitAction(Application app, long time) {
        this.previous.handleQuitAction(app, time);
    }

    @Override
    public void handleOpenFilesAction(Application app, long time, String[] files) {
        // AppKit treats a plain command-line argument as a file to open, and the app opens those itself
        List<String> filesToOpen = Arrays.stream(files)
                .filter(file -> !this.unreportedArguments.remove(file))
                .toList();
        if (!filesToOpen.isEmpty()) {
            this.openFiles.accept(filesToOpen);
        }
    }

    @Override
    public void handlePreferencesChanged(Map<String, Object> preferences) {
        this.previous.handlePreferencesChanged(preferences);
    }
}
