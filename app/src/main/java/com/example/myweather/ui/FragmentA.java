package com.example.myweather.ui;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.preference.PreferenceManager;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.myweather.manager.LocationManager;
import com.example.myweather.R;
import com.example.myweather.model.Forecast;
import com.example.myweather.model.Weather;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;

// 首页天气显示 - 单次定位模式
public class FragmentA extends Fragment {

    private TextView locationTextView;
    private LocationManager locationManager;
    private SwipeRefreshLayout swipeRefreshLayout;
    private boolean isFirstResume = true;
    private SharedPreferences locationPreferences;
    private static final String LOCATION_PREFS = "location_preferences";
    private static final String KEY_CITY = "city";
    private static final String KEY_DISTRICT = "district";
    private static final String KEY_ADDRESS = "address";
    private static final int REQUEST_CODE_CHOOSE_CITY = 1;

    // 添加一个变量来保存当前显示的位置信息
    private String currentLocationText = "";
    private boolean isRefreshing = false;
    private Handler handler = new Handler(Looper.getMainLooper());
    private String backupLocationText = "";

    private ScrollView weatherLayout;
    private TextView titleCity;
    private TextView titleUpdateTime;
    private TextView degreeText;
    private TextView weatherInfoText;
    private LinearLayout forecastLayout;
    private TextView aqiText;
    private TextView pm25Text;
    private TextView comfortText;
    private TextView carWashText;
    private TextView sportText;

    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_a, container, false);

        // 初始化SharedPreferences
        locationPreferences = requireContext().getSharedPreferences(LOCATION_PREFS, Context.MODE_PRIVATE);
        // 初始化视图
        swipeRefreshLayout = view.findViewById(R.id.swipe_refresh_layout);      // 下拉刷新
        locationTextView = view.findViewById(R.id.title_city);        // 定位信息
        locationTextView.setOnClickListener(v -> {
            Intent intent = new Intent(getActivity(), ChooseArea.class);
            startActivityForResult(intent,REQUEST_CODE_CHOOSE_CITY);
        });

        // 初始化各控件
        weatherLayout = view.findViewById(R.id.weather_layout);
        titleCity = view.findViewById(R.id.title_city);
        titleUpdateTime = view.findViewById(R.id.title_update_time);
        degreeText = view.findViewById(R.id.degree_text);
        weatherInfoText = view.findViewById(R.id.weather_info_text);
        forecastLayout = view.findViewById(R.id.forecast_layout);
        aqiText = view.findViewById(R.id.aqi_text);
        pm25Text = view.findViewById(R.id.pm25_text);
        comfortText = view.findViewById(R.id.comfort_text);
        carWashText = view.findViewById(R.id.car_wash_text);
        sportText = view.findViewById(R.id.sport_text);

        // 设置下拉刷新样式
        swipeRefreshLayout.setColorSchemeResources(android.R.color.holo_blue_bright);
        // 设置下拉刷新监听器
        swipeRefreshLayout.setOnRefreshListener(() -> {
            // 下拉刷新时执行单次定位
            isRefreshing = true;
            performSingleLocation();
        });
        // 初始化定位管理器
        locationManager = LocationManager.getInstance(requireContext());
        // 先显示存储的位置信息
        showStoredLocation();

        return view;
    }
    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQUEST_CODE_CHOOSE_CITY && resultCode == Activity.RESULT_OK) {
            if (data != null) {
                String weatherId = data.getStringExtra("weather_id");
                if (weatherId != null) {
                    // 请求天气信息
                    requestWeather(weatherId);
                }
            }
        }
    }
    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(getActivity());
        String weatherString = prefs.getString("weather", null);
        if (weatherString != null) {
            // 有缓存时直接解析天气数据
            Weather weather = Utility.handleWeatherResponse(weatherString);
            showWeatherInfo(weather);
        } else {
            // 无缓存时去服务器查询天气
//            String weatherId = getArguments() != null ? getArguments().getString("weather_id") : null;
//            if (weatherId != null) {
//                weatherLayout.setVisibility(View.INVISIBLE);
//                requestWeather(weatherId);
//            }else {
////                Toast.makeText(getActivity(), "天气id无效", Toast.LENGTH_SHORT).show();
//            }
        }
    }

    /**
     * 根据天气id请求城市天气信息
     */
    public void requestWeather(final String weatherId) {
        String weatherUrl = "http://guolin.tech/api/weather?cityid=" +
                weatherId + "&key=bc0418b57b2d4918819d3974ac1285d9";
        HttpUtil.sendOkHttpRequest(weatherUrl, new Callback() {
            @Override
            public void onResponse(Call call, Response response) throws IOException {
                final String responseText = response.body().string();
                final Weather weather = Utility.handleWeatherResponse(responseText);
                if (getActivity() != null) {
                    getActivity().runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (weather != null && "ok".equals(weather.status)) {
                                SharedPreferences.Editor editor = PreferenceManager.
                                        getDefaultSharedPreferences(getActivity()).
                                        edit();
                                editor.putString("weather", responseText);
                                editor.apply();
                                showWeatherInfo(weather);
                            } else {
                                Toast.makeText(getActivity(), "获取天气信息失败",
                                        Toast.LENGTH_SHORT).show();
                            }
                        }
                    });
                }
            }

            @Override
            public void onFailure(Call call, IOException e) {
                e.printStackTrace();
                if (getActivity() != null) {
                    getActivity().runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(getActivity(), "获取天气信息失败",
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            }
        });
    }

    /**
     * 处理并展示Weather实体类中的数据
     */
    private void showWeatherInfo(Weather weather) {
        String cityName = weather.basic.cityName;
        String updateTime = weather.basic.update.updateTime.split(" ")[1];
        String degree = weather.now.temperature + "℃";
        String weatherInfo = weather.now.more.info;
        titleCity.setText(cityName);
        titleUpdateTime.setText(updateTime);
        degreeText.setText(degree);
        weatherInfoText.setText(weatherInfo);
        forecastLayout.removeAllViews();
        for (Forecast forecast : weather.forecastList) {
            View view = LayoutInflater.from(getActivity()).inflate(R.layout.forecast_item, forecastLayout, false);
            TextView dateText = view.findViewById(R.id.date_text);
            TextView infoText = view.findViewById(R.id.info_text);
            TextView maxText = view.findViewById(R.id.max_text);
            TextView minText = view.findViewById(R.id.min_text);
            dateText.setText(forecast.date);
            infoText.setText(forecast.more.info);
            maxText.setText(forecast.temperature.max);
            minText.setText(forecast.temperature.min);
            forecastLayout.addView(view);
        }
        if (weather.aqi != null) {
            aqiText.setText(weather.aqi.city.aqi);
            pm25Text.setText(weather.aqi.city.pm25);
        }
        String comfort = "舒适度：" + weather.suggestion.comfort.info;
        String carWash = "洗车指数：" + weather.suggestion.carWash.info;
        String sport = "运动建议：" + weather.suggestion.sport.info;
        comfortText.setText(comfort);
        carWashText.setText(carWash);
        sportText.setText(sport);
        weatherLayout.setVisibility(View.VISIBLE);
    }

    // 提供一个静态方法创建Fragment实例并传递参数
    public static FragmentA newInstance(String weatherId) {
        FragmentA fragment = new FragmentA();
        Bundle args = new Bundle();
        args.putString("weather_id", weatherId);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (isFirstResume) {
            // 第一次进入时只显示存储的位置信息，不立即定位
            isFirstResume = false;
        } else {
            // 非第一次进入时，刷新显示存储的位置信息
            showStoredLocation();
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        // 停止定位以节省资源
        if (locationManager != null) {
            locationManager.stopLocation();
        }
        // 移除所有待处理的消息
        handler.removeCallbacksAndMessages(null);
    }

    private void showStoredLocation() {
        // 如果正在刷新，不更新显示
        if (isRefreshing) {
            return;
        }
        // 尝试从SharedPreferences获取存储的位置信息
        String city = locationPreferences.getString(KEY_CITY, "");
        String district = locationPreferences.getString(KEY_DISTRICT, "");
        String address = locationPreferences.getString(KEY_ADDRESS, "");
        if (!city.isEmpty()) {
            currentLocationText = city;
            if (!district.isEmpty()) {
                currentLocationText += " " + district;
            }
            locationTextView.setText(currentLocationText);
        } else {
            // 如果SharedPreferences中没有数据，尝试获取上次存储的位置信息
            LocationManager.LocationData storedLocation = locationManager.getStoredLocation();
            if (storedLocation != null && storedLocation.isValid()) {
                currentLocationText = storedLocation.city;
                if (storedLocation.district != null && !storedLocation.district.isEmpty()) {
                    currentLocationText += " " + storedLocation.district;
                }
                locationTextView.setText(currentLocationText);
                // 保存到SharedPreferences
                saveLocationToPreferences(storedLocation);
            } else {
                // 只有在确实没有位置信息时才显示提示
                if (currentLocationText.isEmpty()) {
                    currentLocationText = "暂无位置信息，请下拉刷新进行定位";
                    locationTextView.setText(currentLocationText);
                } else {
                    // 保留当前显示的位置信息
                    locationTextView.setText(currentLocationText);
                }
            }
        }
    }

    private void saveLocationToPreferences(LocationManager.LocationData locationData) {
        SharedPreferences.Editor editor = locationPreferences.edit();
        editor.putString(KEY_CITY, locationData.city);
        editor.putString(KEY_DISTRICT, locationData.district);
        editor.putString(KEY_ADDRESS, locationData.address);
        editor.apply();
    }

    private void performSingleLocation() {
        // 保存当前显示的位置信息作为备选
        backupLocationText = currentLocationText;
        // 检查定位权限
        if (!locationManager.checkLocationPermission(requireContext())) {
            // 即使没有权限，也保持显示当前位置信息
            Toast.makeText(requireContext(), "需要定位权限才能获取位置信息", Toast.LENGTH_SHORT).show();
            swipeRefreshLayout.setRefreshing(false);
            isRefreshing = false;
            // 确保位置信息不为空
            if (currentLocationText.isEmpty() || currentLocationText.equals("暂无位置信息，请下拉刷新进行定位")) {
                showStoredLocation();
            }
            return;
        }
        // 显示"正在重新定位..."提示
        locationTextView.setText("正在重新定位...");
        // 确保UI更新立即生效
        locationTextView.post(() -> {
            // 延迟一小段时间再开始定位，确保用户能看到提示
            handler.postDelayed(() -> {
                // 启动单次定位
                locationManager.startLocation(new LocationManager.OnLocationResultListener() {
                    @Override
                    public void onLocationSuccess(double latitude, double longitude,
                                                  String address, String city, String district) {
                        // 确保在主线程更新UI
                        requireActivity().runOnUiThread(() -> {
                            // 定位成功，更新UI
                            String locationInfo = city;
                            if (district != null && !district.isEmpty()) {
                                locationInfo += " " + district;
                            }
                            // 更新当前显示的位置文本
                            currentLocationText = locationInfo;
                            locationTextView.setText(locationInfo);
                            swipeRefreshLayout.setRefreshing(false);
                            isRefreshing = false;
                            // 保存到SharedPreferences
                            LocationManager.LocationData locationData = new LocationManager.LocationData(
                                    latitude, longitude, address, city, district,
                                    System.currentTimeMillis(), "single"
                            );
                            saveLocationToPreferences(locationData);

                            Toast.makeText(requireContext(), "位置信息已更新", Toast.LENGTH_SHORT).show();
                        });
                    }
                    @Override
                    public void onLocationFailed(String errorMessage) {
                        // 确保在主线程更新UI
                        requireActivity().runOnUiThread(() -> {
                            // 定位失败，恢复之前的位置信息
                            currentLocationText = backupLocationText;
                            locationTextView.setText(currentLocationText);

                            swipeRefreshLayout.setRefreshing(false);
                            isRefreshing = false;
                            Toast.makeText(requireContext(), "定位失败: " + errorMessage, Toast.LENGTH_SHORT).show();

                            // 确保位置信息不为空
                            if (currentLocationText.isEmpty() || currentLocationText.equals("暂无位置信息，请下拉刷新进行定位")) {
                                showStoredLocation();
                            }
                        });
                    }
                }, LocationManager.LocationMode.SINGLE);
            }, 300); // 延迟300毫秒，确保用户能看到"正在重新定位..."提示
        });
    }

}