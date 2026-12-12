package com.termux.terminal;

import java.io.InputStream;
import java.io.OutputStream;

/**
 * The process behind a {@link TerminalSession}: a pty and the program running on it.
 *
 * <p>The default implementation, {@link JniTerminalProcess}, spawns the program itself through
 * {@link JNI#createSubprocess}. A host that already owns a terminal -- an application embedding
 * this emulator, with the pty created elsewhere -- supplies its own implementation through
 * {@link TerminalSession#TerminalSession(TerminalProcess, Integer, TerminalSessionClient)}, and the
 * session then drives that pty exactly as it drives a spawned one: the same reader, writer and
 * waiter threads, the same queues, the same callbacks.
 *
 * <p>I/O is exposed as streams, not a raw file descriptor, so a host whose pty is not a plain fd
 * (a relay over a socket, for instance) can serve it just as well as one that is.
 */
public interface TerminalProcess {

    /**
     * Opens the pty and starts the program on it. Called once.
     *
     * @param rows       the initial number of terminal rows.
     * @param columns    the initial number of terminal columns.
     * @param cellWidth  the width of a character cell in pixels, 0 when unknown.
     * @param cellHeight the height of a character cell in pixels, 0 when unknown.
     * @param processId  a one-element array the process id is written into; 0 when the host has no
     *                   single program to name (a console tty, for instance).
     */
    void start(int rows, int columns, int cellWidth, int cellHeight, int[] processId);

    /** What the program writes; the session's reader consumes it until end of stream. */
    InputStream input();

    /** What the program reads, as keystrokes; the session's writer feeds it. */
    OutputStream output();

    /**
     * Tells the pty how large the screen is, so the program on the other side learns it.
     */
    void setWindowSize(int rows, int columns, int cellWidth, int cellHeight);

    /**
     * Blocks until the program ends.
     *
     * @return its exit status, or the negated signal that stopped it.
     */
    int waitFor();

    /**
     * Releases the pty and the program. Called once the program has ended.
     */
    void close();

    /**
     * Ends the program as forcibly as the host can. Called by
     * {@link TerminalSession#finishIfRunning()}.
     */
    void kill();
}