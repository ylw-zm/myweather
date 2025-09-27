package com.example.myweather.ui;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.fragment.app.Fragment;

import com.amap.api.maps.AMap;
import com.amap.api.maps.CameraUpdateFactory;
import com.amap.api.maps.MapView;
import com.amap.api.maps.MapsInitializer;
import com.amap.api.maps.model.LatLng;
import com.amap.api.maps.model.MarkerOptions;
import com.example.myweather.manager.LocationManager;
import com.example.myweather.R;

// 第三页，地图实时定位（间隔定位模式）
public class FragmentC extends Fragment implements LocationManager.OnLocationResultListener {

    private MapView mMapView;
    private AMap aMap;
    private LocationManager locationManager;
    private TextView tvLocationInfo;
    private boolean isFirstResume = true;
    private boolean isFirstLocation = true;
    private boolean isLocationActive = false;
    private Handler locationHandler;
    private static final long LOCATION_INTERVAL = 30000; // 30秒定位间隔
    private SharedPreferences locationPreferences;
    private static final String LOCATION_PREFS = "location_preferences";
    private static final String KEY_CITY = "city";
    private static final String KEY_DISTRICT = "district";
    private static final String KEY_ADDRESS = "address";
    private static final String KEY_LATITUDE = "latitude";
    private static final String KEY_LONGITUDE = "longitude";

    // 地图移动相关变量
    private LatLng lastCameraPosition;
    private static final double SIGNIFICANT_MOVE_DISTANCE = 1000.0; // 移动超过1公里才重新定位

    private final ActivityResultLauncher<String[]> locationPermissionRequest =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> {
                        Boolean fineLocationGranted = result.get(Manifest.permission.ACCESS_FINE_LOCATION);
                        Boolean coarseLocationGranted = result.get(Manifest.permission.ACCESS_COARSE_LOCATION);

                        if (Boolean.TRUE.equals(fineLocationGranted) || Boolean.TRUE.equals(coarseLocationGranted)) {
                            onPermissionGranted();
                        } else {
                            onPermissionDenied();
                        }
                    });

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_c, container, false);

        // 初始化SharedPreferences
        locationPreferences = requireContext().getSharedPreferences(LOCATION_PREFS, Context.MODE_PRIVATE);

        locationManager = LocationManager.getInstance(requireContext());
        tvLocationInfo = view.findViewById(R.id.tv_location_info);
        locationHandler = new Handler(Looper.getMainLooper());

        initMapView(view, savedInstanceState);

        // 先显示存储的位置信息
        showStoredLocationOnMap();

        return view;
    }

    private void initMapView(View view, Bundle savedInstanceState) {
        initPrivacyCompliance();
        mMapView = view.findViewById(R.id.map);
        mMapView.onCreate(savedInstanceState);

        if (aMap == null) {
            aMap = mMapView.getMap();
            setupMap();
        }
    }

    private void setupMap() {
        aMap.setMyLocationEnabled(true);
        aMap.getUiSettings().setMyLocationButtonEnabled(true);
        aMap.setLocationSource(locationManager);

        aMap.setOnMapClickListener(latLng -> {
            if (!hasLocationPermission()) {
                requestLocationPermission();
            }
        });

        aMap.setOnMapLoadedListener(() -> {
            checkAndRequestLocationPermission();
        });

        // 修改地图移动监听 - 只在用户移动过多时触发重新定位
        aMap.setOnCameraChangeListener(new AMap.OnCameraChangeListener() {
            @Override
            public void onCameraChange(com.amap.api.maps.model.CameraPosition cameraPosition) {
                // 这里不做处理，只记录位置变化
            }

            @Override
            public void onCameraChangeFinish(com.amap.api.maps.model.CameraPosition cameraPosition) {
                LatLng newPosition = cameraPosition.target;

                // 如果是第一次记录位置，直接保存不检查
                if (lastCameraPosition == null) {
                    lastCameraPosition = newPosition;
                    return;
                }

                // 计算移动距离
                float[] results = new float[1];
                android.location.Location.distanceBetween(
                        lastCameraPosition.latitude, lastCameraPosition.longitude,
                        newPosition.latitude, newPosition.longitude,
                        results
                );

                float distanceMoved = results[0];

                // 如果移动距离超过阈值，触发重新定位
                if (distanceMoved > SIGNIFICANT_MOVE_DISTANCE) {
                    if (hasLocationPermission()) {
                        locationManager.triggerMapRelocation();
                        lastCameraPosition = newPosition; // 更新最后记录的位置
                        Log.d("FragmentC", "地图移动较多，重新定位中");
                    }
                }
            }
        });
    }

    private void showStoredLocationOnMap() {
        // 先尝试从SharedPreferences获取存储的位置信息
        String city = locationPreferences.getString(KEY_CITY, "");
        String district = locationPreferences.getString(KEY_DISTRICT, "");
        String address = locationPreferences.getString(KEY_ADDRESS, "");
        double latitude = Double.longBitsToDouble(locationPreferences.getLong(KEY_LATITUDE, 0));
        double longitude = Double.longBitsToDouble(locationPreferences.getLong(KEY_LONGITUDE, 0));

        if (!city.isEmpty() && latitude != 0 && longitude != 0) {
            String locationText = String.format("上次位置: %s %s\n%s",
                    city, district, address);
            tvLocationInfo.setText(locationText);

            if (aMap != null) {
                LatLng latLng = new LatLng(latitude, longitude);
                aMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 15f));
                aMap.clear();

                MarkerOptions markerOptions = new MarkerOptions()
                        .position(latLng)
                        .title("上次位置")
                        .snippet(address);
                aMap.addMarker(markerOptions);

                // 记录初始相机位置
                lastCameraPosition = latLng;
            }
        } else {
            // 如果SharedPreferences中没有数据，尝试获取上次存储的位置信息
            LocationManager.LocationData storedLocation = locationManager.getStoredLocation();
            if (storedLocation != null && storedLocation.isValid()) {
                String locationText = String.format("上次位置: %s %s\n%s",
                        storedLocation.city, storedLocation.district, storedLocation.address);
                tvLocationInfo.setText(locationText);

                if (aMap != null) {
                    LatLng latLng = new LatLng(storedLocation.latitude, storedLocation.longitude);
                    aMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 15f));
                    aMap.clear();

                    MarkerOptions markerOptions = new MarkerOptions()
                            .position(latLng)
                            .title("上次位置")
                            .snippet(storedLocation.address);
                    aMap.addMarker(markerOptions);

                    // 记录初始相机位置
                    lastCameraPosition = latLng;
                }

                // 保存到SharedPreferences
                saveLocationToPreferences(storedLocation);
            } else {
                tvLocationInfo.setText("暂无位置信息，请进行定位");
            }
        }
    }

    private void saveLocationToPreferences(LocationManager.LocationData locationData) {
        SharedPreferences.Editor editor = locationPreferences.edit();
        editor.putString(KEY_CITY, locationData.city);
        editor.putString(KEY_DISTRICT, locationData.district);
        editor.putString(KEY_ADDRESS, locationData.address);
        editor.putLong(KEY_LATITUDE, Double.doubleToRawLongBits(locationData.latitude));
        editor.putLong(KEY_LONGITUDE, Double.doubleToRawLongBits(locationData.longitude));
        editor.apply();
    }

    private void checkAndRequestLocationPermission() {
        if (hasLocationPermission()) {
            startPeriodicLocation();
        } else {
            tvLocationInfo.setText("请授予定位权限以获取位置信息");
            requestLocationPermission();
        }
    }

    private boolean hasLocationPermission() {
        return locationManager.checkLocationPermission(requireContext());
    }

    private void requestLocationPermission() {
        locationPermissionRequest.launch(new String[]{
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
        });
    }

    private void onPermissionGranted() {
        Toast.makeText(requireContext(), "定位权限已授予", Toast.LENGTH_SHORT).show();
        startPeriodicLocation();
    }

    private void onPermissionDenied() {
        tvLocationInfo.setText("定位权限被拒绝，无法获取位置信息");
        Toast.makeText(requireContext(), "定位权限被拒绝，部分功能无法使用", Toast.LENGTH_LONG).show();
    }

    private void startPeriodicLocation() {
        if (hasLocationPermission() && !isLocationActive) {
            isLocationActive = true;

            // 先显示存储的位置信息
            showStoredLocationOnMap();

            // 添加定位中提示
            String currentText = tvLocationInfo.getText().toString();
            tvLocationInfo.setText(currentText + "\n正在获取位置信息...");

            locationManager.startLocation(this, LocationManager.LocationMode.MAP);

            // 设置定时定位任务
            locationHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (isLocationActive) {
                        // 先显示存储的位置信息
                        showStoredLocationOnMap();

                        // 添加定位中提示
                        String currentText = tvLocationInfo.getText().toString();
                        if (!currentText.contains("正在获取位置信息")) {
                            tvLocationInfo.setText(currentText + "\n正在获取位置信息...");
                        }

                        locationManager.triggerMapRelocation();
                        locationHandler.postDelayed(this, LOCATION_INTERVAL);
                    }
                }
            }, LOCATION_INTERVAL);
        }
    }

    private void stopPeriodicLocation() {
        isLocationActive = false;
        locationHandler.removeCallbacksAndMessages(null);
        locationManager.stopLocation();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mMapView != null) {
            mMapView.onResume();
        }

        if (isFirstResume) {
            // 第一次进入时只显示存储的位置，不立即定位
            isFirstResume = false;
        } else if (hasLocationPermission()) {
            // 后续进入时启动地图定位
            startPeriodicLocation();
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (mMapView != null) {
            mMapView.onPause();
        }
        stopPeriodicLocation();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mMapView != null) {
            mMapView.onDestroy();
        }
        stopPeriodicLocation();
        locationManager.destroy();
    }

    @Override
    public void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (mMapView != null) {
            mMapView.onSaveInstanceState(outState);
        }
    }

    @Override
    public void onLocationSuccess(double latitude, double longitude, String address, String city, String district) {
        if (isFirstLocation) {
            Toast.makeText(requireContext(), "定位成功", Toast.LENGTH_SHORT).show();
            isFirstLocation = false;
        }

        // 保存到SharedPreferences
        LocationManager.LocationData locationData = new LocationManager.LocationData(
                latitude, longitude, address, city, district,
                System.currentTimeMillis(), "map"
        );
        saveLocationToPreferences(locationData);

        updateLocationUI(latitude, longitude, address, city, district);
    }

    private void updateLocationUI(double latitude, double longitude, String address,
                                  String city, String district) {
        String locationText = String.format("定位成功: %s %s\n%s", city, district, address);
        tvLocationInfo.setText(locationText);

        if (aMap != null) {
            LatLng latLng = new LatLng(latitude, longitude);
            aMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 15f));
            aMap.clear();

            MarkerOptions markerOptions = new MarkerOptions()
                    .position(latLng)
                    .title("当前位置")
                    .snippet(address);
            aMap.addMarker(markerOptions);

            // 更新最后记录的相机位置
            lastCameraPosition = latLng;
        }
    }

    @Override
    public void onLocationFailed(String errorMessage) {
        // 定位失败时，保持显示存储的位置信息
        showStoredLocationOnMap();

        // 添加错误信息
        String currentText = tvLocationInfo.getText().toString();
        if (!currentText.contains("定位失败")) {
            tvLocationInfo.setText(currentText + "\n定位失败: " + errorMessage);
        }

        Log.e("FragmentC", "定位失败: " + errorMessage);
    }

    private void initPrivacyCompliance() {
        try {
            MapsInitializer.updatePrivacyShow(requireContext(), true, true);
            MapsInitializer.updatePrivacyAgree(requireContext(), true);
        } catch (Exception e) {
            Log.e("FragmentC", "隐私合规设置失败: " + e.getMessage());
        }
    }
}