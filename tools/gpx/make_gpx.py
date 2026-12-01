#!/usr/bin/env python3
import math
import os
from datetime import datetime, timezone

EARTH_RADIUS = 6371000.0  # meters

def haversine(lat1, lon1, lat2, lon2):
    phi1 = math.radians(lat1)
    phi2 = math.radians(lat2)
    dphi = math.radians(lat2 - lat1)
    dlambda = math.radians(lon2 - lon1)

    a = math.sin(dphi / 2.0)**2 + math.cos(phi1) * math.cos(phi2) * math.sin(dlambda / 2.0)**2
    c = 2.0 * math.atan2(math.sqrt(a), math.sqrt(1.0 - a))
    return EARTH_RADIUS * c

def interpolate_points(waypoints, step_m=7.0, speed_mps=1.4):
    """
    Given a list of (lat, lng) waypoints, interpolate points every step_m meters.
    Returns a list of tuples: (lat, lon, elapsed_seconds).
    """
    if not waypoints:
        return []

    result = []
    current_time = 0.0

    # Start with first point
    curr_lat, curr_lon = waypoints[0]
    result.append((curr_lat, curr_lon, current_time))

    for next_lat, next_lon in waypoints[1:]:
        dist = haversine(curr_lat, curr_lon, next_lat, next_lon)
        if dist == 0:
            continue

        num_steps = int(math.ceil(dist / step_m))

        for i in range(1, num_steps + 1):
            fraction = min(1.0, (i * step_m) / dist)
            lat = curr_lat + fraction * (next_lat - curr_lat)
            lon = curr_lon + fraction * (next_lon - curr_lon)

            segment_dist = step_m if fraction < 1.0 else (dist - (num_steps - 1) * step_m)
            time_inc = segment_dist / speed_mps
            current_time += time_inc

            result.append((lat, lon, current_time))

        curr_lat, curr_lon = next_lat, next_lon

    return result

def write_gpx(waypoints, output_path, track_name="Logit Track"):
    interpolated = interpolate_points(waypoints, step_m=7.0, speed_mps=1.4)

    start_time = datetime(2025, 1, 1, 12, 0, 0, tzinfo=timezone.utc)

    os.makedirs(os.path.dirname(output_path), exist_ok=True)

    lines = [
        '<?xml version="1.0" encoding="UTF-8"?>',
        '<gpx version="1.1" creator="make_gpx.py" xmlns="http://www.topografix.com/GPX/1/1">',
        '  <trk>',
        f'    <name>{track_name}</name>',
        '    <trkseg>'
    ]

    for lat, lon, elapsed in interpolated:
        pt_time = datetime.fromtimestamp(start_time.timestamp() + elapsed, tz=timezone.utc)
        time_str = pt_time.strftime('%Y-%m-%dT%H:%M:%SZ')
        lines.append(f'      <trkpt lat="{lat:.6f}" lon="{lon:.6f}">')
        lines.append(f'        <time>{time_str}</time>')
        lines.append('      </trkpt>')

    lines.extend([
        '    </trkseg>',
        '  </trk>',
        '</gpx>'
    ])

    with open(output_path, 'w', encoding='utf-8') as f:
        f.write('\n'.join(lines) + '\n')
    print(f"Generated {output_path} with {len(interpolated)} points.")

if __name__ == "__main__":
    # 1. Gongneung Walk
    gongneung_waypoints = [
        (37.6318, 127.0772),
        (37.6326, 127.0783),
        (37.6337, 127.0808),
        (37.6200, 127.0845)
    ]
    write_gpx(gongneung_waypoints, "demo/gpx/gongneung_walk.gpx", track_name="Gongneung Walk")

    # 2. Campus Loop (around Seoultech)
    campus_waypoints = [
        (37.6314, 127.0775),
        (37.6330, 127.0778),
        (37.6345, 127.0795),
        (37.6355, 127.0810),
        (37.6335, 127.0820),
        (37.6315, 127.0805),
        (37.6314, 127.0775)
    ]
    write_gpx(campus_waypoints, "demo/gpx/campus_loop.gpx", track_name="Campus Loop")
