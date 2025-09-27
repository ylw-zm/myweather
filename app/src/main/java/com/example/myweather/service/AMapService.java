package com.example.myweather.service;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Query;

// 高德地图API服务接口
public interface AMapService {

    // 逆地理编码API
    @GET("v3/geocode/regeo")
    Call<ReGeoResponse> regeocode(
            @Query("key") String key,
            @Query("location") String location,
            @Query("radius") int radius,
            @Query("extensions") String extensions,
            @Query("batch") boolean batch,
            @Query("roadlevel") int roadlevel
    );

    // 地理编码API
    @GET("v3/geocode/geo")
    Call<GeoResponse> geocode(
            @Query("key") String key,
            @Query("address") String address,
            @Query("city") String city
    );

    // IP定位API
    @GET("v3/ip")
    Call<IpLocationResponse> ipLocation(
            @Query("key") String key
    );

    // 响应数据类
    class ReGeoResponse {
        public String status;
        public String info;
        public Regeocode regeocode;

        public static class Regeocode {
            public String formatted_address;
            public AddressComponent addressComponent;
        }

        public static class AddressComponent {
            public String province;
            public String city;
            public String district;
        }
    }

    class GeoResponse {
        public String status;
        public String info;
        public String infocode;
        public Geocode[] geocodes;

        public static class Geocode {
            public String formatted_address;
            public String province;
            public String city;
            public String district;
            public String location;
        }
    }

    class IpLocationResponse {
        public String status;
        public String info;
        public String infocode;
        public String province;
        public String city;
        public String adcode;
        public String rectangle;
    }
}