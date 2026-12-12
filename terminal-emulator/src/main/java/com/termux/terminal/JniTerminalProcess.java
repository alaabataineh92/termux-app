package com.termux.terminal;

import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;

import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Field;

/**
 * The {@link TerminalProcess} this emulator has always used: a program spawned by
 * {@link JNI#createSubprocess} on a pty the native layer opens.
 *
 * <p>This is the default for {@link TerminalSession}'s spawning constructor; a host that owns the
 * pty itself replaces it and none of this is reached.
 */
final class JniTerminalProcess implements TerminalProcess {

    private int mTerminalFileDescriptor = -1;
    private int mPid;
    private FileDescriptor mWrapped;

    private final String mShellPath;
    private final String mCwd;
    private final String[] mArgs;
    private final String[] mEnv;
    private final TerminalSessionClient mClient;

    JniTerminalProcess(String shellPath, String cwd, String[] args, String[] env,
                       TerminalSessionClient client) {
        this.mShellPath = shellPath;
        this.mCwd = cwd;
        this.mArgs = args;
        this.mEnv = env;
        this.mClient = client;
    }

    @Override
    public void start(int rows, int columns, int cellWidth, int cellHeight, int[] processId) {
        mTerminalFileDescriptor = JNI.createSubprocess(mShellPath, mCwd, mArgs, mEnv, processId,
            rows, columns, cellWidth, cellHeight);
        mPid = processId[0];
        mWrapped = wrapFileDescriptor(mTerminalFileDescriptor, mClient);
    }

    @Override
    public InputStream input() {
        return new FileInputStream(mWrapped);
    }

    @Override
    public OutputStream output() {
        return new FileOutputStream(mWrapped);
    }

    @Override
    public void setWindowSize(int rows, int columns, int cellWidth, int cellHeight) {
        JNI.setPtyWindowSize(mTerminalFileDescriptor, rows, columns, cellWidth, cellHeight);
    }

    @Override
    public int waitFor() {
        return JNI.waitFor(mPid);
    }

    @Override
    public void close() {
        if (mTerminalFileDescriptor >= 0) {
            JNI.close(mTerminalFileDescriptor);
            mTerminalFileDescriptor = -1;
        }
    }

    @Override
    public void kill() {
        if (mPid <= 0) return;
        try {
            Os.kill(mPid, OsConstants.SIGKILL);
        } catch (ErrnoException e) {
            Logger.logWarn(mClient, "TerminalProcess", "Failed sending SIGKILL: " + e.getMessage());
        }
    }

    static FileDescriptor wrapFileDescriptor(int fileDescriptor, TerminalSessionClient client) {
        FileDescriptor result = new FileDescriptor();
        try {
            Field descriptorField;
            try {
                descriptorField = FileDescriptor.class.getDeclaredField("descriptor");
            } catch (NoSuchFieldException e) {
                // For desktop java:
                descriptorField = FileDescriptor.class.getDeclaredField("fd");
            }
            descriptorField.setAccessible(true);
            descriptorField.set(result, fileDescriptor);
        } catch (NoSuchFieldException | IllegalAccessException | IllegalArgumentException e) {
            Logger.logStackTraceWithMessage(client, "TerminalProcess", "Error accessing FileDescriptor#descriptor private field", e);
            System.exit(1);
        }
        return result;
    }
}