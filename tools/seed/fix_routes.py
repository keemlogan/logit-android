#!/usr/bin/env python3
import os
import json
import math
import time
import copy
import urllib.request
import urllib.error
import sys

CACHE_DIR = os.path.join(os.path.dirname(__file__), ".route_cache")
LOGS_PATH = os.path.join(os.path.dirname(__file__), "logs.json")

def haversine(lat1, lng1, lat2, lng2):
    R = 6371000  # Earth radius in meters
    phi1 = math.radians(lat1)
    phi2 = math.radians(lat2)
    dphi = math.radians(lat2 - lat1)
    dlambda = math.radians(lng2 - lng1)
    a = math.sin(dphi / 2)**2 + math.cos(phi1) * math.cos(phi2) * math.sin(dlambda / 2)**2
    return 2 * R * math.asin(math.sqrt(a))

def order_spots(spots):
    if not spots:
        return spots
    ordered = [spots[0]]
    unvisited = list(spots[1:])
    while unvisited:
        current = ordered[-1]
        cur_lat = current['location']['lat']
        cur_lng = current['location']['lng']

        # Find nearest unvisited spot
        nearest = min(unvisited, key=lambda s: haversine(cur_lat, cur_lng, s['location']['lat'], s['location']['lng']))
        ordered.append(nearest)
        unvisited.remove(nearest)
    return ordered

def thin_route(route_points, max_points=300):
    if len(route_points) <= max_points:
        return route_points
    step = (len(route_points) - 1) / (max_points - 1)
    thinned = []
    for i in range(max_points):
        idx = int(round(i * step))
        thinned.append(route_points[min(idx, len(route_points) - 1)])
    thinned[0] = route_points[0]
    thinned[-1] = route_points[-1]
    return thinned

def validate_route(route_points, spots, distance_meters):
    if distance_meters < 100:
        return False, f"Distance {distance_meters:.1f}m is under 100m"
    for spot in spots:
        s_lat = spot['location']['lat']
        s_lng = spot['location']['lng']
        min_dist = min(haversine(s_lat, s_lng, pt['lat'], pt['lng']) for pt in route_points)
        if min_dist > 300:
            return False, f"Spot '{spot.get('title', spot.get('id'))}' is {min_dist:.1f}m away from the route (exceeds 300m)"
    return True, ""

def fetch_osrm_route(spots, log_id):
    os.makedirs(CACHE_DIR, exist_ok=True)
    cache_file = os.path.join(CACHE_DIR, f"{log_id}.json")

    if os.path.exists(cache_file):
        with open(cache_file, "r", encoding="utf-8") as f:
            return json.load(f)

    # Build coordinates string: lng1,lat1;lng2,lat2;...
    coords_list = [f"{s['location']['lng']},{s['location']['lat']}" for s in spots]
    coords_str = ";".join(coords_list)

    url = f"https://routing.openstreetmap.de/routed-foot/route/v1/foot/{coords_str}?overview=full&geometries=geojson"

    req = urllib.request.Request(url, headers={'User-Agent': 'LogitFixRoutes/1.0'})
    time.sleep(1)  # Wait 1 second between requests

    with urllib.request.urlopen(req) as response:
        data = json.loads(response.read().decode('utf-8'))

    # Save to cache
    with open(cache_file, "w", encoding="utf-8") as f:
        json.dump(data, f, indent=2)

    return data

def parse_only_arg():
    only_logs = None
    args = sys.argv[1:]
    i = 0
    while i < len(args):
        if args[i] == '--only' and i + 1 < len(args):
            val = args[i+1]
            only_logs = set(v.strip() for v in val.replace(',', ' ').split() if v.strip())
            i += 2
        elif args[i].startswith('--only='):
            val = args[i].split('=', 1)[1]
            only_logs = set(v.strip() for v in val.replace(',', ' ').split() if v.strip())
            i += 1
        else:
            i += 1
    return only_logs

def main():
    if not os.path.exists(LOGS_PATH):
        print(f"Error: {LOGS_PATH} not found.")
        return

    with open(LOGS_PATH, "r", encoding="utf-8") as f:
        logs = json.load(f)

    only_logs = parse_only_arg()

    updated_count = 0
    failed_count = 0

    for log in logs:
        log_id = log.get("id")
        if only_logs and log_id not in only_logs:
            continue

        spots = log.get("spots", [])
        if len(spots) < 2:
            continue

        # Work on a deep copy of spots
        spots_copy = copy.deepcopy(spots)

        # 1) Order spots by nearest-neighbor walk starting from current first spot
        ordered_spots = order_spots(spots_copy)

        # Renumber spot IDs in that order
        parts = log_id.split('_')
        log_num = parts[1] if len(parts) > 1 else "01"

        for idx, spot in enumerate(ordered_spots):
            spot["id"] = f"spot_{log_num}_{idx + 1}"

        is_far_log = log_id in ('log_33', 'log_34')

        try:
            if is_far_log:
                raise ValueError("Log spots are too far apart to walk; using straight-line multi-mode route.")

            osrm_data = fetch_osrm_route(ordered_spots, log_id)
            if not osrm_data.get("routes"):
                raise ValueError("No routes returned by OSRM")

            route_obj = osrm_data["routes"][0]
            distance_meters = float(route_obj["distance"])
            geometry_coords = route_obj["geometry"]["coordinates"]

            raw_route = [{"lat": pt[1], "lng": pt[0]} for pt in geometry_coords]
            thinned_route = thin_route(raw_route, max_points=300)

            valid, reason = validate_route(thinned_route, ordered_spots, distance_meters)
            if not valid:
                raise ValueError(f"Route validation failed: {reason}")

            # 3) Update log fields for normal valid OSRM route
            log["spots"] = ordered_spots
            log["distanceMeters"] = distance_meters
            log["route"] = thinned_route
            log["segments"] = [{"from": 0, "to": len(thinned_route) - 1, "mode": "WALK"}]

            started_at = log.get("startedAt", int(time.time() * 1000))
            duration_sec = (distance_meters / 1.2) + (len(ordered_spots) * 20 * 60)
            duration_ms = int(duration_sec * 1000)
            ended_at = started_at + duration_ms

            log["endedAt"] = ended_at
            if "createdAt" in log:
                log["createdAt"] = ended_at

            for idx, spot in enumerate(ordered_spots):
                spot["time"] = started_at + int((idx + 1) * duration_ms / (len(ordered_spots) + 1))

            updated_count += 1
            print(f"Successfully updated route for {log_id}")

        except Exception as e:
            if is_far_log:
                print(f"Notice for {log_id}: {e}. Generating straight-line multi-mode route...")
                route_points = [{"lat": s['location']['lat'], 'lng': s['location']['lng']} for s in ordered_spots]
                distance_meters = 0.0
                raw_segments = []
                for i in range(len(ordered_spots) - 1):
                    p1 = ordered_spots[i]['location']
                    p2 = ordered_spots[i+1]['location']
                    d = haversine(p1['lat'], p1['lng'], p2['lat'], p2['lng'])
                    distance_meters += d
                    mode = "WALK" if d <= 300 else ("BOAT" if log_id == "log_34" else "VEHICLE")
                    raw_segments.append({"from": i, "to": i+1, "mode": mode})

                # Merge adjacent segments with same mode
                merged_segments = []
                for seg in raw_segments:
                    if not merged_segments:
                        merged_segments.append(seg)
                    else:
                        prev = merged_segments[-1]
                        if prev["mode"] == seg["mode"]:
                            prev["to"] = seg["to"]
                        else:
                            merged_segments.append(seg)

                log["spots"] = ordered_spots
                log["distanceMeters"] = distance_meters
                log["route"] = route_points
                log["segments"] = merged_segments

                started_at = log.get("startedAt", int(time.time() * 1000))
                speed = 8.0 if log_id == "log_33" else 5.0
                duration_sec = (distance_meters / speed) + (len(ordered_spots) * 20 * 60)
                duration_ms = int(duration_sec * 1000)
                ended_at = started_at + duration_ms

                log["endedAt"] = ended_at
                if "createdAt" in log:
                    log["createdAt"] = ended_at

                for idx, spot in enumerate(ordered_spots):
                    spot["time"] = started_at + int((idx + 1) * duration_ms / (len(ordered_spots) + 1))

                updated_count += 1
                print(f"Successfully generated multi-mode straight-line route for {log_id}")
            else:
                print(f"Warning: Failed to fetch/route for {log_id}: {e}. Keeping old data.")
                failed_count += 1

    # Write back to logs.json (pretty, indent=2)
    with open(LOGS_PATH, "w", encoding="utf-8") as f:
        json.dump(logs, f, indent=2, ensure_ascii=False)
        f.write("\n")

    print(f"Finished processing logs. Updated: {updated_count}, Failed/Skipped: {failed_count}.")

if __name__ == "__main__":
    main()
