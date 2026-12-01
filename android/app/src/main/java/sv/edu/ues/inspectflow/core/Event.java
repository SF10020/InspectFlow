package sv.edu.ues.inspectflow.core;

import androidx.annotation.Nullable;

/** Envoltorio para eventos de un solo consumo (navegación, mensajes) expuestos con LiveData. */
public class Event<T> {

    private final T content;
    private boolean handled;

    public Event(T content) {
        this.content = content;
    }

    @Nullable
    public T getIfNotHandled() {
        if (handled) {
            return null;
        }
        handled = true;
        return content;
    }

    public T peek() {
        return content;
    }
}
