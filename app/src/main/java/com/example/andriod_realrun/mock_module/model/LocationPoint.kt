package com.example.andriod_realrun.mock_module.model

import android.os.Parcel
import android.os.Parcelable

class LocationPoint() : Parcelable {
    var lng: String = ""
    var lat: String = ""

    companion object CREATOR : Parcelable.Creator<LocationPoint> {
        override fun createFromParcel(parcel: Parcel): LocationPoint {
            return LocationPoint(parcel)
        }

        override fun newArray(size: Int): Array<LocationPoint?> {
            return Array(size) { null }
        }
    }

    private constructor(inParcel: Parcel) : this() {
        readFromParcel(inParcel)
    }

    override fun writeToParcel(outParcel: Parcel, flags: Int) {
        outParcel.writeString(lng)
        outParcel.writeString(lat)
    }

    private fun readFromParcel(inParcel: Parcel) {
        lng = inParcel.readString() ?: ""
        lat = inParcel.readString() ?: ""
    }

    override fun describeContents(): Int {
        return 0
    }
}