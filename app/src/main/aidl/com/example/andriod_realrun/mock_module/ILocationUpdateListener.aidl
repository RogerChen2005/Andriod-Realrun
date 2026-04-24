package com.example.andriod_realrun.mock_module;

import com.example.andriod_realrun.mock_module.model.LocationPoint;

interface ILocationUpdateListener {
    void onRouteUpdated(in List<LocationPoint> points);
    void onMockingStatusChanged(boolean isMocking);
}
