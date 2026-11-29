package com.pocketlab.domain

/** Educational starting points, not automatic calibration or certified measurement protocols. */
enum class ExperimentPreset(val instruments:Set<Instrument>,val durationSeconds:Int){
    MOTION(setOf(Instrument.ACCELEROMETER,Instrument.GYROSCOPE,Instrument.VIBRATION),30),
    SOUND(setOf(Instrument.AUDIO_LEVEL,Instrument.AUDIO_SPECTRUM),30),
    ENVIRONMENT(setOf(Instrument.LIGHT,Instrument.PRESSURE,Instrument.TEMPERATURE,Instrument.HUMIDITY),60),
    ORIENTATION(setOf(Instrument.MAGNETOMETER,Instrument.INCLINATION,Instrument.COMPASS),30),
    LIGHT_COMPARISON(setOf(Instrument.LIGHT),60),
    BAROMETRIC_HEIGHT(setOf(Instrument.PRESSURE,Instrument.ALTITUDE),60),
    WIFI_COVERAGE(setOf(Instrument.WIFI),60),
    COLOR_COMPARISON(setOf(Instrument.COLOR),30),
    PROXIMITY_TEST(setOf(Instrument.PROXIMITY),30),
    TILT_TEST(setOf(Instrument.INCLINATION),30),
    ROTATION_TEST(setOf(Instrument.GYROSCOPE),30),
    GNSS_ACCURACY(setOf(Instrument.GPS),90),
    MAGNETIC_FIELD(setOf(Instrument.MAGNETOMETER),30),
    VIBRATION_TEST(setOf(Instrument.VIBRATION),30);
    fun availableIn(available:Set<Instrument>):Set<Instrument> = instruments.intersect(available)
}
