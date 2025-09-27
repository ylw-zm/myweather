package com.example.myweather.manager;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Location;
import android.util.Log;

import androidx.core.content.ContextCompat;

import com.amap.api.location.AMapLocation;
import com.amap.api.location.AMapLocationClient;
import com.amap.api.location.AMapLocationClientOption;
import com.amap.api.location.AMapLocationListener;
import com.amap.api.maps.LocationSource;
import com.amap.api.services.core.LatLonPoint;
import com.amap.api.services.geocoder.GeocodeResult;
import com.amap.api.services.geocoder.GeocodeSearch;
import com.amap.api.services.geocoder.RegeocodeAddress;
import com.amap.api.services.geocoder.RegeocodeQuery;
import com.amap.api.services.geocoder.RegeocodeResult;
import com.example.myweather.service.AMapService;
import com.example.myweather.service.NetworkManager;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

// 定位管理器 - 处理所有定位逻辑
public class LocationManager implements LocationSource, AMapLocationListener, GeocodeSearch.OnGeocodeSearchListener {

    private static final String AMAP_API_KEY = "ac98e332f6bf94e3f7353e6a957c9a81";
    private static final float MIN_DISTANCE_CHANGE = 10.0f; // 10米最小变化距离
    private static final long MAP_LOCATION_INTERVAL = 30000; // 地图定位30秒间隔
    private static final String TAG = "LocationManager";
    private static final String PREF_NAME = "location_storage";
    private static final String KEY_LATITUDE = "latitude";
    private static final String KEY_LONGITUDE = "longitude";
    private static final String KEY_ADDRESS = "address";
    private static final String KEY_CITY = "city";
    private static final String KEY_DISTRICT = "district";
    private static final String KEY_TIMESTAMP = "timestamp";
    private static final String KEY_LOCATION_TYPE = "location_type";

    private static LocationManager instance;

    private Context context;
    private OnLocationChangedListener mapLocationListener;
    private OnLocationResultListener resultListener;

    // 高德地图定位相关
    private AMapLocationClient locationClient;
    private AMapLocationClientOption locationOption;
    private GeocodeSearch geocodeSearch;
    private AMapService aMapService;

    // 定位结果存储
    private double latitude;        // 维度
    private double longitude;       // 经度
    private String address;         // 地址
    private String city;            // 城市
    private String district;        // 区县
    private String locationType;    // 定位类型

    // 定位状态管理
    private long lastLocationTime = 0;
    private double lastLatitude = 0;
    private double lastLongitude = 0;
    private LocationMode currentMode = LocationMode.SINGLE;
    private boolean isLocationStarted = false;
    private boolean isMapLocationActive = false;

    public enum LocationMode {
        SINGLE,         // 单次定位
        MAP             // 地图定位
    }

    public interface OnLocationResultListener {
        void onLocationSuccess(double latitude, double longitude, String address, String city, String district);
        void onLocationFailed(String errorMessage);
    }

    private LocationManager(Context context) {
        this.context = context.getApplicationContext();
        initLocation();
        initGeocodeSearch();
        initNetworkService();
        // 初始化时加载上次存储的位置信息
        loadStoredLocation();
    }

    public static synchronized LocationManager getInstance(Context context) {
        if (instance == null) {
            instance = new LocationManager(context);
        }
        return instance;
    }

    private void initLocation() {
        try {
            locationClient = new AMapLocationClient(context);
            locationOption = new AMapLocationClientOption();

            // 设置默认定位参数（单次定位）
            locationOption.setLocationMode(AMapLocationClientOption.AMapLocationMode.Hight_Accuracy);
            locationOption.setOnceLocation(true);
            locationOption.setNeedAddress(true);
            locationOption.setWifiScan(true);
            locationOption.setLocationCacheEnable(false);

            locationClient.setLocationOption(locationOption);
            locationClient.setLocationListener(this);
        } catch (Exception e) {
            Log.e(TAG, "初始化定位失败: " + e.getMessage());
        }
    }

    private void initGeocodeSearch() {
        try {
            geocodeSearch = new GeocodeSearch(context);
            geocodeSearch.setOnGeocodeSearchListener(this);
        } catch (Exception e) {
            Log.e(TAG, "初始化地理编码失败: " + e.getMessage());
        }
    }

    private void initNetworkService() {
        aMapService = NetworkManager.getInstance(context).createService(AMapService.class);
    }

    public boolean checkLocationPermission(Context context) {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                        == PackageManager.PERMISSION_GRANTED;
    }

    // 开始定位（根据模式）
    public void startLocation(OnLocationResultListener listener, LocationMode mode) {
        this.resultListener = listener;
        this.currentMode = mode;
        this.locationType = mode == LocationMode.SINGLE ? "single" : "map";
        // 先使用存储的位置信息渲染UI
        if (listener != null && hasStoredLocation()) {
            LocationData storedLocation = getStoredLocation();
            if (storedLocation != null && storedLocation.isValid()) {
                listener.onLocationSuccess(
                        storedLocation.latitude,
                        storedLocation.longitude,
                        storedLocation.address,
                        storedLocation.city,
                        storedLocation.district
                );
            }
        }
        if (!checkLocationPermission(context)) {
            return;
        }
        if (locationClient != null) {
            configureLocationOption(mode);
            locationClient.setLocationOption(locationOption);

            if (!isLocationStarted) {
                locationClient.startLocation();
                isLocationStarted = true;
            }
        }
    }

    private void configureLocationOption(LocationMode mode) {
        switch (mode) {
            case SINGLE:
                locationOption.setOnceLocation(true);
                locationOption.setInterval(0);
                break;
            case MAP:
                locationOption.setOnceLocation(false);
                locationOption.setInterval(MAP_LOCATION_INTERVAL); // 30秒一次
                locationOption.setSensorEnable(true); // 启用传感器
                locationOption.setLocationCacheEnable(false); // 禁用缓存
                isMapLocationActive = true;
                break;
        }
    }

    public void stopLocation() {
        if (locationClient != null && isLocationStarted) {
            locationClient.stopLocation();
            isLocationStarted = false;
            isMapLocationActive = false;
        }
    }

    @Override
    public void onLocationChanged(AMapLocation aMapLocation) {
        if (aMapLocation != null && aMapLocation.getErrorCode() == 0) {
            handleLocationSuccess(aMapLocation);
        } else {
            handleLocationFailure(aMapLocation);
        }
    }

    private void handleLocationSuccess(AMapLocation aMapLocation) {
        double newLatitude = aMapLocation.getLatitude();
        double newLongitude = aMapLocation.getLongitude();
        long currentTime = System.currentTimeMillis();

        // 检查位置变化是否足够大
        boolean shouldUpdate = shouldUpdateLocation(newLatitude, newLongitude, currentTime);

        if (shouldUpdate) {
            updateLocationData(newLatitude, newLongitude, currentTime);

            // 优先使用AMapLocation中的地址信息
            if (aMapLocation.getAddress() != null && !aMapLocation.getAddress().isEmpty()) {
                address = aMapLocation.getAddress();
                city = aMapLocation.getCity();
                district = aMapLocation.getDistrict();
                notifyLocationSuccess();
                saveLocationToStorage();
            } else {
                performReverseGeocode(latitude, longitude);
            }

            // 通知地图更新
            if (mapLocationListener != null) {
                mapLocationListener.onLocationChanged(aMapLocation);
            }
        }
    }

    private boolean shouldUpdateLocation(double newLat, double newLng, long currentTime) {
        // 单次定位总是更新
        if (currentMode == LocationMode.SINGLE) {
            return true;
        }

        // 计算距离变化
        float[] results = new float[1];
        Location.distanceBetween(lastLatitude, lastLongitude, newLat, newLng, results);
        float distance = results[0];

        // 检查时间间隔
        long timeDiff = currentTime - lastLocationTime;

        // 只有距离变化大或时间间隔长时才更新
        return (distance > MIN_DISTANCE_CHANGE) || (timeDiff > MAP_LOCATION_INTERVAL);
    }

    private void updateLocationData(double newLat, double newLng, long currentTime) {
        latitude = newLat;
        longitude = newLng;
        lastLocationTime = currentTime;
        lastLatitude = newLat;
        lastLongitude = newLng;
    }

    private void performReverseGeocode(double latitude, double longitude) {
        if (NetworkManager.NetworkUtils.isNetworkAvailable(context)) {
            LatLonPoint point = new LatLonPoint(latitude, longitude);
            RegeocodeQuery query = new RegeocodeQuery(point, 200, GeocodeSearch.AMAP);
            geocodeSearch.getFromLocationAsyn(query);
        } else {
            performReverseGeocodeByRetrofit(latitude, longitude);
        }
    }

    private void performReverseGeocodeByRetrofit(double latitude, double longitude) {
        String locationStr = longitude + "," + latitude;

        Call<AMapService.ReGeoResponse> call = aMapService.regeocode(
                AMAP_API_KEY,
                locationStr,
                1000,
                "base",
                false,
                0
        );

        call.enqueue(new Callback<AMapService.ReGeoResponse>() {
            @Override
            public void onResponse(Call<AMapService.ReGeoResponse> call, Response<AMapService.ReGeoResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    AMapService.ReGeoResponse reGeoResponse = response.body();
                    if ("1".equals(reGeoResponse.status) && reGeoResponse.regeocode != null) {
                        address = reGeoResponse.regeocode.formatted_address;
                        if (reGeoResponse.regeocode.addressComponent != null) {
                            city = reGeoResponse.regeocode.addressComponent.city;
                            district = reGeoResponse.regeocode.addressComponent.district;
                        }
                        notifyLocationSuccess();
                        saveLocationToStorage();
                    } else {
                        handleGeocodeFailure("逆地理编码API返回失败: " + reGeoResponse.info);
                    }
                } else {
                    handleGeocodeFailure("网络请求失败: " + response.message());
                }
            }

            @Override
            public void onFailure(Call<AMapService.ReGeoResponse> call, Throwable t) {
                handleGeocodeFailure("网络请求异常: " + t.getMessage());
            }
        });
    }

    @Override
    public void onRegeocodeSearched(RegeocodeResult result, int rCode) {
        if (rCode == 1000 && result != null && result.getRegeocodeAddress() != null) {
            RegeocodeAddress address = result.getRegeocodeAddress();
            this.address = address.getFormatAddress();
            this.city = address.getCity();
            this.district = address.getDistrict();
            notifyLocationSuccess();
            saveLocationToStorage();
        } else {
            handleGeocodeFailure("逆地理编码失败，错误码: " + rCode);
        }
    }

    @Override
    public void onGeocodeSearched(GeocodeResult geocodeResult, int i) {
        // 正向地理编码回调
    }

    private void handleGeocodeFailure(String errorMessage) {
        Log.e(TAG, errorMessage);
        if (resultListener != null) {
            resultListener.onLocationSuccess(latitude, longitude,
                    "位置: " + latitude + ", " + longitude,
                    city != null ? city : "",
                    district != null ? district : "");
        }
    }

    private void handleLocationFailure(AMapLocation aMapLocation) {
        String errorInfo = "定位失败";
        if (aMapLocation != null) {
            errorInfo = "定位失败,错误码:" + aMapLocation.getErrorCode() +
                    ",错误信息:" + aMapLocation.getErrorInfo();
        }

        Log.e(TAG, errorInfo);

        if (resultListener != null) {
            resultListener.onLocationFailed(errorInfo);
            if (currentMode == LocationMode.SINGLE) {
                stopLocation();
            }
        }
    }

    private void notifyLocationSuccess() {
        if (resultListener != null) {
            resultListener.onLocationSuccess(latitude, longitude, address, city, district);
            // 单次定位成功后停止
            if (currentMode == LocationMode.SINGLE) {
                stopLocation();
            }
        }
    }

    private void saveLocationToStorage() {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();

        editor.putString(KEY_LATITUDE, String.valueOf(latitude));
        editor.putString(KEY_LONGITUDE, String.valueOf(longitude));
        editor.putString(KEY_ADDRESS, address != null ? address : "");
        editor.putString(KEY_CITY, city != null ? city : "");
        editor.putString(KEY_DISTRICT, district != null ? district : "");
        editor.putLong(KEY_TIMESTAMP, System.currentTimeMillis());
        editor.putString(KEY_LOCATION_TYPE, locationType != null ? locationType : "");

        editor.apply();

        Log.d(TAG, "位置信息已保存: " + latitude + ", " + longitude + ", " + address);
    }

    private void loadStoredLocation() {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);

        try {
            latitude = Double.parseDouble(prefs.getString(KEY_LATITUDE, "0"));
            longitude = Double.parseDouble(prefs.getString(KEY_LONGITUDE, "0"));
            address = prefs.getString(KEY_ADDRESS, "");
            city = prefs.getString(KEY_CITY, "");
            district = prefs.getString(KEY_DISTRICT, "");
            locationType = prefs.getString(KEY_LOCATION_TYPE, "");

            Log.d(TAG, "已加载存储的位置信息: " + latitude + ", " + longitude + ", " + address);
        } catch (NumberFormatException e) {
            Log.e(TAG, "加载存储的位置信息失败: " + e.getMessage());
            // 重置为默认值
            latitude = 0;
            longitude = 0;
            address = "";
            city = "";
            district = "";
            locationType = "";
        }
    }

    public boolean hasStoredLocation() {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        double lat = Double.parseDouble(prefs.getString(KEY_LATITUDE, "0"));
        double lng = Double.parseDouble(prefs.getString(KEY_LONGITUDE, "0"));

        // 检查是否有有效的经纬度
        return lat != 0 && lng != 0;
    }

    public LocationData getStoredLocation() {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);

        try {
            double lat = Double.parseDouble(prefs.getString(KEY_LATITUDE, "0"));
            double lng = Double.parseDouble(prefs.getString(KEY_LONGITUDE, "0"));
            String addr = prefs.getString(KEY_ADDRESS, "");
            String cty = prefs.getString(KEY_CITY, "");
            String dist = prefs.getString(KEY_DISTRICT, "");
            long timestamp = prefs.getLong(KEY_TIMESTAMP, 0);
            String type = prefs.getString(KEY_LOCATION_TYPE, "");

            return new LocationData(lat, lng, addr, cty, dist, timestamp, type);
        } catch (NumberFormatException e) {
            Log.e(TAG, "获取存储的位置信息失败: " + e.getMessage());
            return null;
        }
    }

    public void clearStoredLocation() {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().clear().apply();
        Log.d(TAG, "已清除所有存储的位置信息");
    }

    @Override
    public void activate(OnLocationChangedListener listener) {
        this.mapLocationListener = listener;
        if (locationClient != null && !isLocationStarted) {
            startLocation(null, LocationMode.MAP);
        }
    }

    @Override
    public void deactivate() {
        this.mapLocationListener = null;
        if (isMapLocationActive) {
            stopLocation();
        }
    }

    public void destroy() {
        stopLocation();
        if (locationClient != null) {
            locationClient.onDestroy();
        }
        instance = null;
    }

    // 手动触发地图重新定位（当用户滑动地图时调用）
    public void triggerMapRelocation() {
        if (isMapLocationActive && locationClient != null) {
            locationClient.stopLocation();
            locationClient.startLocation();
        }
    }

    public static class LocationData {
        public double latitude;
        public double longitude;
        public String address;
        public String city;
        public String district;
        public long timestamp;
        public String locationType;

        public LocationData(double latitude, double longitude, String address,
                            String city, String district, long timestamp, String locationType) {
            this.latitude = latitude;
            this.longitude = longitude;
            this.address = address;
            this.city = city;
            this.district = district;
            this.timestamp = timestamp;
            this.locationType = locationType;
        }

        public boolean isValid() {
            return latitude != 0 && longitude != 0;
        }

        public String getFormattedLocation() {
            if (address != null && !address.isEmpty()) {
                return address;
            } else {
                return String.format("纬度: %.6f, 经度: %.6f", latitude, longitude);
            }
        }
    }
}