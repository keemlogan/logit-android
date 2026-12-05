#!/usr/bin/env python3
import os
import json
import math
import time
import copy
import urllib.request
import urllib.error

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

def main():
    if not os.path.exists(LOGS_PATH):
        print(f"Error: {LOGS_PATH} not found.")
        return

    with open(LOGS_PATH, "r", encoding="utf-8") as f:
        logs = json.load(f)

    updated_count = 0
    failed_count = 0

    for log in logs:
        log_id = log.get("id")
        spots = log.get("spots", [])
        if len(spots) < 2:
            continue

        # Work on a deep copy of spots
        spots_copy = copy.deepcopy(spots)

        # 1) Order spots by nearest-neighbour walk starting from current first spot
        ordered_spots = order_spots(spots_copy)

        # Renumber spot IDs in that order
        parts = log_id.split('_')
        log_num = parts[1] if len(parts) > 1 else "01"

        for idx, spot in enumerate(ordered_spots):
            spot["id"] = f"spot_{log_num}_{idx + 1}"

        # 2) Ask OSRM foot router
        try:
            osrm_data = fetch_osrm_route(ordered_spots, log_id)
            if not osrm_data.get("routes"):
                raise ValueError("No routes returned by OSRM")

            route_obj = osrm_data["routes"][0]
            distance_meters = float(route_obj["distance"])
            geometry_coords = route_obj["geometry"]["coordinates"]

            raw_route = [{"lat": pt[1], "lng": pt[0]} for pt in geometry_coords]
            thinned_route = thin_route(raw_route, max_points=300)

            # 3) Update log fields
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
            print(f"Warning: Failed to fetch/route for {log_id}: {e}. Keeping old data.")
            failed_count += 1

    # Write back to logs.json (pretty, indent=2)
    with open(LOGS_PATH, "w", encoding="utf-8") as f:
        json.dump(logs, f, indent=2, ensure_ascii=False)
        f.write("\n")

    print(f"Finished processing logs. Updated: {updated_count}, Failed/Skipped: {failed_count}.")

if __name__ == "__main__":
    main()
