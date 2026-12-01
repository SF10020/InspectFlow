package sv.edu.ues.inspectflow.ui.catalogs;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;

import sv.edu.ues.inspectflow.R;
import sv.edu.ues.inspectflow.core.Validators;
import sv.edu.ues.inspectflow.databinding.FragmentLocationFormBinding;
import sv.edu.ues.inspectflow.domain.GeoLocation;
import sv.edu.ues.inspectflow.ui.common.MapsUtils;
import sv.edu.ues.inspectflow.ui.common.UiUtils;

/**
 * Alta/edición de ubicaciones (ADMIN): nombre, dirección, punto de referencia y el punto en el
 * mapa de Google Maps (tocar el mapa coloca el marcador; también se puede arrastrar).
 */
public class LocationFormFragment extends Fragment {

    private static final String MAP_TAG = "locationMap";
    private static final float ZOOM_POINT = 16f;
    private static final float ZOOM_DEFAULT = 12f;

    private FragmentLocationFormBinding binding;
    private LocationFormViewModel viewModel;
    private GoogleMap map;
    private Marker marker;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentLocationFormBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(LocationFormViewModel.class);
        viewModel.init(requireArguments().getString("locationId"));

        binding.back.txtBack.setText(R.string.back);
        binding.back.getRoot().setOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        binding.txtTitle.setText(viewModel.isNew() ? R.string.new_location : R.string.edit_location);

        if (MapsUtils.isMapEnabled()) {
            setupMap();
        } else {
            binding.mapWrapper.setVisibility(View.GONE);
            binding.txtMapHint.setText(R.string.map_not_configured);
        }
        binding.btnClearPoint.setOnClickListener(v -> {
            viewModel.latitude = null;
            viewModel.longitude = null;
            renderPoint(false);
        });
        binding.btnSave.setOnClickListener(v -> save());

        viewModel.ready().observe(getViewLifecycleOwner(), ready -> {
            if (!Boolean.TRUE.equals(ready)) {
                return;
            }
            fillFormOnce();
            renderPoint(true);
        });
        viewModel.errors().observe(getViewLifecycleOwner(), event -> {
            String message = event.getIfNotHandled();
            if (message != null) {
                UiUtils.snackbar(binding.getRoot(), message);
            }
        });
        viewModel.saved().observe(getViewLifecycleOwner(), event -> {
            if (event.getIfNotHandled() != null) {
                NavHostFragment.findNavController(this).navigateUp();
            }
        });
        renderCoordinates();
    }

    private void fillFormOnce() {
        if (viewModel.formFilled) {
            return;
        }
        viewModel.formFilled = true;
        if (viewModel.existing != null) {
            binding.inputName.setText(viewModel.existing.name);
            binding.inputAddress.setText(viewModel.existing.address);
            binding.inputReference.setText(viewModel.existing.reference);
            binding.inputDescription.setText(viewModel.existing.description);
        }
    }

    // ------------------------------------------------------------------ mapa

    private void setupMap() {
        SupportMapFragment fragment = (SupportMapFragment) getChildFragmentManager().findFragmentByTag(MAP_TAG);
        if (fragment == null) {
            fragment = SupportMapFragment.newInstance();
            getChildFragmentManager().beginTransaction()
                    .replace(R.id.mapContainer, fragment, MAP_TAG)
                    .commitNow();
        }
        fragment.getMapAsync(googleMap -> {
            if (binding == null) {
                return;
            }
            map = googleMap;
            map.getUiSettings().setZoomControlsEnabled(true);
            map.getUiSettings().setMapToolbarEnabled(false);
            map.setOnMapClickListener(latLng -> {
                viewModel.latitude = latLng.latitude;
                viewModel.longitude = latLng.longitude;
                renderPoint(false);
            });
            map.setOnMarkerDragListener(new GoogleMap.OnMarkerDragListener() {
                @Override
                public void onMarkerDragStart(@NonNull Marker m) {
                }

                @Override
                public void onMarkerDrag(@NonNull Marker m) {
                }

                @Override
                public void onMarkerDragEnd(@NonNull Marker m) {
                    viewModel.latitude = m.getPosition().latitude;
                    viewModel.longitude = m.getPosition().longitude;
                    renderCoordinates();
                }
            });
            renderPoint(true);
        });
    }

    /** Coloca/quita el marcador según el punto del ViewModel. */
    private void renderPoint(boolean moveCamera) {
        renderCoordinates();
        if (map == null) {
            return;
        }
        if (GeoLocation.hasPoint(viewModel.latitude, viewModel.longitude)) {
            LatLng point = new LatLng(viewModel.latitude, viewModel.longitude);
            if (marker == null) {
                marker = map.addMarker(new MarkerOptions().position(point).draggable(true));
            } else {
                marker.setPosition(point);
            }
            if (moveCamera) {
                map.moveCamera(CameraUpdateFactory.newLatLngZoom(point, ZOOM_POINT));
            }
        } else {
            if (marker != null) {
                marker.remove();
                marker = null;
            }
            if (moveCamera) {
                map.moveCamera(CameraUpdateFactory.newLatLngZoom(
                        new LatLng(GeoLocation.DEFAULT_LATITUDE, GeoLocation.DEFAULT_LONGITUDE), ZOOM_DEFAULT));
            }
        }
    }

    private void renderCoordinates() {
        if (binding == null) {
            return;
        }
        boolean hasPoint = GeoLocation.hasPoint(viewModel.latitude, viewModel.longitude);
        binding.txtCoordinates.setText(hasPoint
                ? getString(R.string.map_point_value, GeoLocation.format(viewModel.latitude, viewModel.longitude))
                : getString(R.string.map_point_none));
        binding.btnClearPoint.setVisibility(hasPoint ? View.VISIBLE : View.GONE);
    }

    // ------------------------------------------------------------------ guardar

    private void save() {
        String name = UiUtils.text(binding.inputName);
        binding.tilName.setError(null);
        if (Validators.isBlank(name)) {
            binding.tilName.setError(getString(R.string.error_name));
            return;
        }
        viewModel.save(name, UiUtils.text(binding.inputAddress), UiUtils.text(binding.inputReference),
                UiUtils.text(binding.inputDescription));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        map = null;
        marker = null;
        binding = null;
    }
}
