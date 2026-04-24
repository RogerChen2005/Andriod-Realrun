# Andriod-Realrun

Android + Xposed module for route-based location mocking for `net.crigh.mysport` (浙大体艺).

## What It Does

- Imports route JSON files.
- Lets you choose one active route.
- Starts/stops mocking with one main button.
- Provides motion tuning in settings:
  - Velocity (m/s)
  - Speed waggle (m/s)
  - Position waggle (m)

## Requirements

Before running, make sure:

1. Your Android device is rooted.
2. Xposed/LSPosed is installed and working.
3. This module is enabled in Xposed/LSPosed.
4. Target app is installed (project notes mention `net.crigh.mysport`).
5. Android version is compatible with this app build (`minSdk = 34`).

## App Usage Flow

1. In **Main**, tap **Import New Route** and pick a JSON file.
2. Choose route from **Active Route** dropdown.
3. Tap **START** to begin mocking, **STOP** to end.
4. (Optional) In **Manage Routes**, delete imported routes.
5. (Optional) In **Settings**, tune velocity/waggle behavior.

## Route JSON Format

`lat` and `lng` are currently modeled as strings in code.

```json
{
  "name": "Morning Run",
  "points": [
    {
      "lat": "39.908722",
      "lng": "116.397499"
    },
    {
      "lat": "39.909000",
      "lng": "116.398200"
    }
  ]
}
```

Notes:

- Use valid coordinate values.
- At least one point is required for meaningful mocking behavior.

## Troubleshooting

- **START button disabled**: select a route first in `Active Route`.
- **Route import fails**: verify JSON structure and field names (`name`, `points`, `lat`, `lng`).
- **No mock effect in target app**:
  - confirm module is enabled in Xposed/LSPosed
  - verify target app/process is being hooked
- **Check logs**:

```powershell
adb logcat -s RouteViewModel LocationService LocationHook
```

## Disclaimer

Use responsibly and comply with app terms of service.

## Inspirations 

[iOSRealRun](https://github.com/iOSRealRun/iOSRealRun-cli-17)

