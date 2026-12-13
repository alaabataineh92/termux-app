package com.termux.app;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;
import com.termux.shared.shell.command.ExecutionCommand;
import com.termux.terminal.TerminalSession;
import com.termux.terminal.TerminalSessionClient;

/**
 * How a host embeds Termux's terminal screen (D-P8-16).
 *
 * <p>Termux's screen assumes it is the whole app: it installs a bootstrap prefix and spawns the
 * program it shows. A host that already has a pty -- a container runtime, say -- needs neither. This
 * one class is the fork's additive seam for that. With nothing set, Termux behaves exactly as
 * upstream does.
 */
public final class TermuxHost {

    private TermuxHost() {}

    /**
     * The intent extra a host passes to name what a new session should run on.
     *
     * <p>It is opaque to Termux: only the host's own {@link SessionFactory} reads it. It exists so
     * the host's screen can be started for one of its own resources (a container, say) without
     * Termux having to know what that is.
     */
    public static final String EXTRA_HOST_TOKEN =
        "com.termux.intent.extra.EXTRA_HOST_TOKEN";

    /** Returns an {@link Intent} extra by name, or {@code null}. */
    public interface HostProvider {
        /**
         * Called at the very start of {@link TermuxActivity#onCreate}, before the screen binds its
         * service. Returns the bundle of host settings, or {@code null} to leave Termux alone.
         */
        @Nullable
        String hostToken(@Nullable android.content.Intent intent);
    }

    @Nullable private static volatile HostProvider sProvider;
    @Nullable private static volatile SessionFactory sFactoryForScreen;
    @Nullable private static volatile String sScreenToken;

    /**
     * Sets how this screen is hosted.
     *
     * @param provider tells the screen which resource it was opened for, from its intent
     * @param factory  supplies the session, or {@code null} to let Termux spawn its own
     * @param installBootstrap whether Termux may install a prefix (a host that owns its ptys says no)
     */
    public static void embed(@Nullable HostProvider provider, @Nullable SessionFactory factory,
                             boolean installBootstrap) {
        sProvider = provider;
        sFactoryForScreen = factory;
        TermuxSession.setSessionFactory(factory == null ? null
            : (command, client) -> factory.create(command, client));
        TermuxInstaller.setBootstrapAllowed(installBootstrap);
    }

    /**
     * Resolves the host for this screen and records its token. Called by {@link TermuxActivity}.
     */
    static void onCreate(@NonNull TermuxActivity activity, @Nullable android.content.Intent intent) {
        HostProvider provider = sProvider;
        sScreenToken = provider == null ? null : provider.hostToken(intent);
    }

    /** The token this screen was opened with, or {@code null}. */
    @Nullable
    public static String screenToken() {
        return sScreenToken;
    }

    /** The factory this screen's sessions come from, or {@code null} for Termux's own. */
    @Nullable
    static SessionFactory screenFactory() {
        return sFactoryForScreen;
    }

    /**
     * Supplies the {@link TerminalSession} every session the screen asks for runs on.
     *
     * <p>The implementation reports the program's process id (0 when the pty has no single program,
     * as a container console does) and serves the pty's bytes as an input and an output stream.
     */
    public interface SessionFactory {
        @Nullable
        TerminalSession create(@NonNull ExecutionCommand command,
                               @NonNull TerminalSessionClient terminalSessionClient);
    }

    /**
     * Embeds Termux's terminal in {@code host}.
     *
     * <p>With a factory, every session is that factory's; with {@code null}, Termux spawns its own
     * program as usual. {@code installBootstrap} controls whether Termux may extract or download a
     * prefix: a host that owns its ptys passes {@code false}.
     */
    public static void embed(@Nullable SessionFactory factory, boolean installBootstrap) {
        TermuxSession.setSessionFactory(factory == null ? null
            : (command, client) -> factory.create(command, client));
        TermuxInstaller.setBootstrapAllowed(installBootstrap);
    }
}