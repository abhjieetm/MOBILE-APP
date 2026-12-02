# Hidden Camera Detector (Android, Kotlin)

A privacy sweep assistant with four tools:

1. **Physical Sweep Checklist**: guided inspection of the usual hiding spots, plus what to do if you find something.
2. **IR / Lens Reflection Viewer**: live camera preview. Use it with the flash off in a dark room to spot IR LEDs, or with the flash on to catch lens glints. Has a front/back switch and an exposure slider.
3. **Wi-Fi Device Scanner**: sweeps your /24 subnet for ports that IP cameras open (RTSP 554, Hikvision 8000, Dahua 37777, XMEye 34567, ONVIF 8899, RTMP 1935) and flags camera-like hostnames.
4. **Magnetic Field Scanner**: magnetometer meter that calibrates a baseline first, then smooths the readings and vibrates on strong spikes.

## Run it
1. Install Android Studio (Koala or newer).
2. **File → Open** this folder. Let it sync. It will download Gradle 8.7 and generate the wrapper.
3. Plug in a real phone with USB debugging on. Emulators have no real camera or magnetometer.
4. Press **Run ▶**. Allow camera access when asked.

## Requirements
- minSdk 24 (Android 7.0), targetSdk 34
- AGP 8.5.2, Kotlin 1.9.24, JDK 17 (bundled with Android Studio)

## Limitations (show these to users)
- Every tool gives **clues, not proof**.
- Cameras that record to an SD card and send nothing out over Wi-Fi or Bluetooth won't appear in the Wi-Fi scan.
- Cameras on a different or hidden network won't appear either.
- The IR viewer only catches cameras with active IR LEDs.
- The magnetic meter also reacts to chargers, speakers, motors and metal.
