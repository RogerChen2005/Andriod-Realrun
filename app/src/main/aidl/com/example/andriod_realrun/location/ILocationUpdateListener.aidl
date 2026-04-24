package com.example.andriod_realrun.location;

import com.example.andriod_realrun.location.LocationPoint;

interface ILocationUpdateListener {
    void onRouteUpdated(in List<LocationPoint> points);
    void onMockingStatusChanged(boolean isMocking);
}
