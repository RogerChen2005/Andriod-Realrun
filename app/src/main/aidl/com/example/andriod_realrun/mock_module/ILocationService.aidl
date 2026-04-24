package com.example.andriod_realrun.mock_module;

import com.example.andriod_realrun.mock_module.model.LocationPoint;
import com.example.andriod_realrun.mock_module.ILocationUpdateListener;

interface ILocationService {
    void setRoute(in List<LocationPoint> points);
    void startMocking();
    void stopMocking();
    void setMotionConfig(double velocityMetersPerSecond, double speedWaggleMetersPerSecond, double positionWaggleMeters);

    boolean isMocking();
    List<LocationPoint> getRoute();
    double getVelocityMetersPerSecond();
    double getSpeedWaggleMetersPerSecond();
    double getPositionWaggleMeters();

    void registerListener(ILocationUpdateListener listener);
    void unregisterListener(ILocationUpdateListener listener);
}
