package com.example.andriod_realrun.location;

import com.example.andriod_realrun.location.LocationPoint;
import com.example.andriod_realrun.location.ILocationUpdateListener;

interface ILocationService {
    void setRoute(in List<LocationPoint> points);
    void startMocking();
    void stopMocking();

    boolean isMocking();
    List<LocationPoint> getRoute();

    void registerListener(ILocationUpdateListener listener);
    void unregisterListener(ILocationUpdateListener listener);
}
