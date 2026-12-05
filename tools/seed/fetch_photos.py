import json
import os
import re
import socket
import time
import urllib.request
import urllib.parse
import urllib.error
import sys

USER_AGENT = "logit-student-project/1.0 (course project)"

def is_allowed_license(license_name):
    if not license_name:
        return False
    ln = license_name.strip()
    ln_lower = ln.lower()
    if ln_lower in ('cc0', 'public domain', 'pd', 'creative commons 0'):
        return True
    if ln_lower.startswith('cc by-sa') or ln_lower.startswith('cc-by-sa'):
        if 'nc' in ln_lower or 'nd' in ln_lower:
            return False
        return True
    if ln_lower.startswith('cc by') or ln_lower.startswith('cc-by'):
        if 'nc' in ln_lower or 'nd' in ln_lower or 'sa' in ln_lower:
            return False
        return True
    return False

def clean_html(raw_html):
    if not raw_html:
        return "Unknown"
    cleanr = re.compile('<.*?>')
    cleared = re.sub(cleanr, '', str(raw_html))
    return cleared.strip()

def fetch_url(url):
    backoff_delays = [5, 10, 20, 40, 60]
    max_attempts = 6

    for attempt in range(1, max_attempts + 1):
        time.sleep(1.5)
        try:
            req = urllib.request.Request(
                url,
                headers={"User-Agent": USER_AGENT}
            )
            with urllib.request.urlopen(req) as response:
                return response.read()
        except urllib.error.HTTPError as e:
            code = e.code
            retry_after = None
            if e.headers:
                ra = e.headers.get('Retry-After')
                if ra:
                    try:
                        retry_after = float(ra)
                    except ValueError:
                        pass

            if code in (429, 503) and attempt < max_attempts:
                delay = retry_after if retry_after is not None else backoff_delays[attempt - 1]
                print(f"HTTP {code} encountered for {url}. Attempt {attempt}/{max_attempts}. Retrying in {delay}s...")
                time.sleep(delay)
                continue
            else:
                raise
        except (urllib.error.URLError, TimeoutError, ConnectionError, OSError, socket.timeout) as e:
            if attempt < max_attempts:
                delay = backoff_delays[attempt - 1]
                print(f"Network error ({e}) for {url}. Attempt {attempt}/{max_attempts}. Retrying in {delay}s...")
                time.sleep(delay)
                continue
            else:
                raise

def make_request(url):
    data = fetch_url(url)
    return json.loads(data.decode('utf-8'))

def save_credits(credits_list, credits_json_path, credits_md_path):
    os.makedirs(os.path.dirname(credits_json_path), exist_ok=True)
    with open(credits_json_path, 'w', encoding='utf-8') as f:
        json.dump(credits_list, f, indent=2, ensure_ascii=False)

    with open(credits_md_path, 'w', encoding='utf-8') as f:
        f.write("# Photo Credits\n\n")
        f.write("This document lists the Wikimedia Commons photo credits for images used in Logit seed spots.\n\n")
        f.write("| File | Title | Author | License | Source Page |\n")
        f.write("|---|---|---|---|---|\n")
        for item in credits_list:
            f.write(f"| `{item['file']}` | {item['title']} | {item['author']} | {item['license']} | [Source]({item['sourceUrl']}) |\n")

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
    base_dir = os.path.dirname(os.path.abspath(__file__))
    logs_path = os.path.join(base_dir, 'logs.json')
    photos_dir = os.path.join(base_dir, 'photos')
    credits_json_path = os.path.join(photos_dir, 'credits.json')
    credits_md_path = os.path.join(base_dir, 'PHOTO_CREDITS.md')

    if not os.path.exists(logs_path):
        print(f"Error: {logs_path} not found.")
        return

    with open(logs_path, 'r', encoding='utf-8') as f:
        logs = json.load(f)

    os.makedirs(photos_dir, exist_ok=True)

    used_titles = set()
    credits_list = []

    if os.path.exists(credits_json_path):
        try:
            with open(credits_json_path, 'r', encoding='utf-8') as f:
                credits_list = json.load(f)
                for item in credits_list:
                    title_val = item.get('title')
                    if title_val:
                        used_titles.add(title_val)
            print(f"Loaded {len(credits_list)} existing credits from {credits_json_path}")
        except Exception as e:
            print(f"Error loading {credits_json_path}: {e}")

    only_logs = parse_only_arg()

    for log in logs:
        log_id = log.get('id')
        if only_logs and log_id not in only_logs:
            continue

        spots = log.get('spots', [])
        log_photos_dir = os.path.join(photos_dir, log_id)

        for spot in spots:
            spot_id = spot.get('id')
            local_photo_path = os.path.join(log_photos_dir, f"{spot_id}.jpg")

            if os.path.exists(local_photo_path):
                print(f"Photo for log {log_id}, spot {spot_id} already exists. Skipping.")
                continue

            location = spot.get('location', {})
            lat = location.get('lat')
            lng = location.get('lng')

            if lat is None or lng is None:
                print(f"Skipping spot {spot_id} in {log_id}: missing coordinates.")
                continue

            print(f"Searching photos for log {log_id}, spot {spot_id} at ({lat}, {lng})...")

            # 1. Geosearch
            geosearch_url = (
                f"https://commons.wikimedia.org/w/api.php?action=query&list=geosearch"
                f"&gsnamespace=6&gscoord={lat}|{lng}&gsradius=500&gslimit=10&format=json"
            )
            try:
                geo_data = make_request(geosearch_url)
            except Exception as e:
                print(f"  Geosearch error: {e}")
                continue

            geosearch_results = geo_data.get('query', {}).get('geosearch', [])
            if not geosearch_results:
                print(f"  No geosearch results found near ({lat}, {lng}).")
                continue

            pageids = [str(item['pageid']) for item in geosearch_results if 'pageid' in item]
            if not pageids:
                continue

            # 2. Imageinfo query
            pageids_str = '|'.join(pageids)
            imageinfo_url = (
                f"https://commons.wikimedia.org/w/api.php?action=query"
                f"&pageids={pageids_str}&prop=imageinfo&iiprop=url|extmetadata|size|mime"
                f"&iiurlwidth=1280&format=json"
            )
            try:
                info_data = make_request(imageinfo_url)
            except Exception as e:
                print(f"  Imageinfo error: {e}")
                continue

            pages = info_data.get('query', {}).get('pages', {})

            selected_image = None
            for pageid, page_info in pages.items():
                imageinfo_list = page_info.get('imageinfo', [])
                title = page_info.get('title', '')
                if not title or title in used_titles:
                    continue
                for info in imageinfo_list:
                    file_url = info.get('url') or info.get('thumburl')
                    if not file_url:
                        continue

                    mime = info.get('mime', '')
                    if mime != 'image/jpeg' and not title.lower().endswith(('.jpg', '.jpeg')):
                        continue

                    width = info.get('width', 0)
                    if width < 800:
                        continue

                    extmetadata = info.get('extmetadata', {})
                    license_name = extmetadata.get('LicenseShortName', {}).get('value', '')
                    if not is_allowed_license(license_name):
                        license_name = extmetadata.get('License', {}).get('value', '')
                        if not is_allowed_license(license_name):
                            continue

                    selected_image = {
                        'pageid': pageid,
                        'title': title,
                        'url': info.get('thumburl') or info.get('url'),
                        'original_url': info.get('url'),
                        'descriptionurl': info.get('descriptionurl', f"https://commons.wikimedia.org/wiki/{title}"),
                        'width': width,
                        'height': info.get('height', 0),
                        'author': clean_html(extmetadata.get('Artist', {}).get('value', 'Unknown')),
                        'license': license_name
                    }
                    break
                if selected_image:
                    break

            if not selected_image:
                print(f"  No suitable photo found for spot {spot_id}.")
                continue

            download_url = selected_image['url']
            os.makedirs(log_photos_dir, exist_ok=True)

            print(f"  Downloading {selected_image['title']} from {download_url}...")
            try:
                photo_data = fetch_url(download_url)
                with open(local_photo_path, 'wb') as out_f:
                    out_f.write(photo_data)
            except Exception as e:
                print(f"  Download error: {e}")
                continue

            used_titles.add(selected_image['title'])
            rel_file_path = f"photos/{log_id}/{spot_id}.jpg"

            credits_list.append({
                'file': rel_file_path,
                'title': selected_image['title'],
                'author': selected_image['author'],
                'license': selected_image['license'],
                'sourceUrl': selected_image['descriptionurl']
            })

            try:
                save_credits(credits_list, credits_json_path, credits_md_path)
                print(f"  Successfully saved {rel_file_path} and updated credits")
            except Exception as e:
                print(f"  Error saving credits: {e}")

    print(f"Finished processing. Total credits: {len(credits_list)}")

if __name__ == '__main__':
    main()
