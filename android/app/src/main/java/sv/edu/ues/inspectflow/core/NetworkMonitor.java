package sv.edu.ues.inspectflow.core;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

/** Expone la conectividad del dispositivo como LiveData. */
public final class NetworkMonitor {

    private final ConnectivityManager cm;
    private final MutableLiveData<Boolean> online = new MutableLiveData<>();
    private Runnable onBecameOnline;

    public NetworkMonitor(Context context) {
        cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        online.postValue(isOnlineNow());
        NetworkRequest request = new NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build();
        cm.registerNetworkCallback(request, new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(@NonNull Network network) {
                online.postValue(true);
                Runnable callback = onBecameOnline;
                if (callback != null) {
                    callback.run();
                }
            }

            @Override
            public void onLost(@NonNull Network network) {
                online.postValue(isOnlineNow());
            }
        });
    }

    public void setOnBecameOnline(Runnable callback) {
        this.onBecameOnline = callback;
    }

    public LiveData<Boolean> online() {
        return online;
    }

    public boolean isOnlineNow() {
        Network active = cm.getActiveNetwork();
        if (active == null) {
            return false;
        }
        NetworkCapabilities caps = cm.getNetworkCapabilities(active);
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }
}
