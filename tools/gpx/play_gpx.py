#!/usr/bin/env python3
import argparse
import os
import shutil
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from datetime import datetime, timezone

def find_adb():
    # 1. Check if adb is on PATH
    adb = shutil.which('adb')
    if adb:
        return adb

    # 2. Check ANDROID_HOME environment variable
    android_home = os.environ.get('ANDROID_HOME')
    if android_home:
        candidate = os.path.join(android_home, 'platform-tools', 'adb')
        if os.path.exists(candidate):
            return candidate

    # 3. Check default Mac SDK path (~/Library/Android/sdk/platform-tools/adb)
    home = os.path.expanduser('~')
    candidate = os.path.join(home, 'Library', 'Android', 'sdk', 'platform-tools', 'adb')
    if os.path.exists(candidate):
        return candidate

    # 4. Check Linux SDK path (~/Android/Sdk/platform-tools/adb)
    candidate = os.path.join(home, 'Android', 'Sdk', 'platform-tools', 'adb')
    if os.path.exists(candidate):
        return candidate

    return 'adb'

def parse_gpx(gpx_path):
    tree = ET.parse(gpx_path)
    root = tree.getroot()

    ns = {}
    if root.tag.startswith('{'):
        ns_uri = root.tag.split('}')[0].strip('{')
        ns = {'gpx': ns_uri}

    points = []
    path_expr = './/gpx:trkpt' if ns else './/trkpt'
    for trkpt in root.findall(path_expr, ns):
        lat = float(trkpt.get('lat'))
        lon = float(trkpt.get('lon'))

        time_elem = trkpt.find('gpx:time' if ns else 'time', ns)
        dt = None
        if time_elem is not None and time_elem.text:
            time_str = time_elem.text.strip()
            try:
                if time_str.endswith('Z'):
                    time_str = time_str[:-1] + '+00:00'
                dt = datetime.fromisoformat(time_str)
            except ValueError:
                try:
                    dt = datetime.strptime(time_str, "%Y-%m-%dT%H:%M:%S%z")
                except ValueError:
                    pass
        points.append((lat, lon, dt))

    return points

def main():
    parser = argparse.ArgumentParser(description="Play a GPX file to the Android emulator via ADB.")
    parser.add_argument("gpx", help="Path to the GPX file")
    parser.add_argument("--speed", type=float, default=4.0, help="Playback speed factor (default: 4.0)")
    args = parser.parse_args()

    if not os.path.exists(args.gpx):
        print(f"Error: GPX file not found at {args.gpx}", file=sys.stderr)
        sys.exit(1)

    adb_bin = find_adb()
    print(f"Using adb at: {adb_bin}")

    print(f"Parsing GPX: {args.gpx}")
    points = parse_gpx(args.gpx)
    if not points:
        print("Error: No trackpoints found in GPX file.", file=sys.stderr)
        sys.exit(1)

    print(f"Loaded {len(points)} trackpoints. Playing back at {args.speed}x speed...")

    prev_time = None

    for i, (lat, lon, dt) in enumerate(points):
        if prev_time is not None and dt is not None:
            delta = (dt - prev_time).total_seconds()
            if delta > 0:
                sleep_time = delta / args.speed
                if sleep_time > 0:
                    time.sleep(sleep_time)
        elif i > 0 and prev_time is None and dt is None:
            time.sleep(1.0 / args.speed)

        if dt is not None:
            prev_time = dt

        cmd = [adb_bin, 'emu', 'geo', 'fix', str(lon), str(lat)]
        result = subprocess.run(cmd, capture_output=True, text=True)
        if result.returncode != 0:
            print(f"Warning: adb emu failed: {result.stderr.strip()}", file=sys.stderr)
        else:
            print(f"[{i+1}/{len(points)}] Sent location: lat={lat}, lon={lon}")

    print("GPX playback finished successfully.")

if __name__ == '__main__':
    main()
