package dev.padviewer;

import dev.padviewer.IInputCallback;

// Runs in a separate process started by Shizuku (shell uid, or root), which may
// read /dev/input/event* without taking the events away from the game.
interface IInputService {
    // Called by Shizuku when the service is stopped (the number is fixed by Shizuku).
    void destroy() = 16777114;

    // Run a command and return its output (stdout and stderr, at most 2 MB).
    String run(in String[] cmd) = 1;

    // Start reading the given nodes, replacing any earlier set. Returns "" or an error.
    String watch(in String[] paths, IInputCallback callback) = 2;

    // Stop reading.
    void unwatch() = 3;
}
