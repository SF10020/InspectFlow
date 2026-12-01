package sv.edu.ues.inspectflow.core;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Hilos de la aplicación: E/S (base de datos y red) y hilo principal (UI). */
public final class AppExecutors {

    private final ExecutorService io = Executors.newFixedThreadPool(3);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Executor main = mainHandler::post;

    public ExecutorService io() {
        return io;
    }

    public Executor main() {
        return main;
    }
}
