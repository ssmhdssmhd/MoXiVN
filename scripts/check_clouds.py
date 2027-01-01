#!/usr/bin/env python3
"""Probe every cloud endpoint in cloud_sources.json and replace a dead primary URL.

The app reads this file at runtime, so a cloud whose source dies is repaired by this job instead of
a new release. The job only rewrites `url`/`previous`; extras are reported, never dropped, because a
standby endpoint may legitimately serve nothing until its site recovers.
"""

import base64
import datetime
import json
import re
import sys
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MANIFEST = ROOT / "cloud_sources.json"
USER_AGENT = "v2rayNG"
TIMEOUT = 20
RETRIES = 2
# A primary below this node count is treated as unusable.
MIN_PRIMARY = 20
# A replacement must serve at least this many nodes to be worth switching to.
MIN_REPLACEMENT = 50

LINK = re.compile(r"(?:ss|ssr|vmess|vless|trojan|hysteria2?|hy2|tuic|anytls)://")
HTML_LINK = re.compile(r"""(?:ss|ssr|vmess|vless|trojan|hysteria2?|hy2|tuic|anytls)://[^\s"'<>\\]+""")


def decode_base64(text):
    compact = re.sub(r"\s+", "", text)
    compact += "=" * (-len(compact) % 4)
    try:
        return base64.b64decode(compact).decode("utf-8", "ignore")
    except Exception:
        return ""


def count_links(body):
    """Node count using the same rules as the app: plain, base64, AutoScrape JSON and HTML."""
    if not body:
        return 0
    trimmed = body.lstrip()
    if trimmed.startswith("{"):
        return len(re.findall(r'"link"\s*:', body))
    if trimmed.startswith("<"):
        return len(HTML_LINK.findall(body))
    decoded = decode_base64(body)
    if decoded and LINK.search(decoded):
        return len(LINK.findall(decoded))
    if LINK.search(body):
        return len(LINK.findall(body))
    return 0


def fetch(url):
    """Returns (http_status, node_count); status is 0 when every attempt failed."""
    status = 0
    for _ in range(RETRIES):
        try:
            request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
            with urllib.request.urlopen(request, timeout=TIMEOUT) as response:
                body = response.read().decode("utf-8", "ignore")
                return response.status, count_links(body)
        except Exception as error:  # noqa: BLE001 - any failure means the endpoint is unreachable
            status = getattr(error, "code", 0)
    return status, 0


def used_urls(clouds):
    urls = set()
    for cloud in clouds:
        urls.add(cloud["url"])
        urls.update(cloud.get("extra") or [])
        urls.update(cloud.get("previous") or [])
    return urls


def pick_replacement(candidates, used):
    best_url, best_count = None, 0
    for candidate in candidates:
        if candidate in used:
            continue
        status, nodes = fetch(candidate)
        print(f"  candidate {status:>3} {nodes:>5} {candidate}", flush=True)
        if nodes > best_count:
            best_url, best_count = candidate, nodes
    if best_count < MIN_REPLACEMENT:
        return None
    return best_url


def main():
    manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
    clouds = manifest.get("clouds") or []
    candidates = manifest.get("candidates") or []
    changed = False

    print("| 云端 | 主源 | 节点数 | 附加源 | 结果 |", flush=True)
    print("| --- | --- | --- | --- | --- |", flush=True)

    for cloud in clouds:
        remarks = cloud.get("remarks", "?")
        status, nodes = fetch(cloud["url"])
        extra_nodes = []
        extra_total = 0
        for extra in cloud.get("extra") or []:
            extra_status, extra_count = fetch(extra)
            if extra_status == 200:
                extra_total += extra_count
                extra_nodes.append(f"{extra_count}")
            else:
                extra_nodes.append(f"HTTP {extra_status}")
        extra_text = " / ".join(extra_nodes) if extra_nodes else "-"
        # A cloud merges its extras on every update, so a small primary still leaves the user with a
        # usable list; only the combined count decides whether a replacement is worth switching to.
        total = nodes + extra_total

        if total >= MIN_PRIMARY:
            print(f"| {remarks} | {status} | {nodes} | {extra_text} | 正常（合计 {total}） |", flush=True)
            continue

        print(f"| {remarks} | {status} | {nodes} | {extra_text} | 失效，查找替换源 |", flush=True)
        replacement = pick_replacement(candidates, used_urls(clouds))
        if replacement is None:
            print(f"| {remarks} | - | - | - | 未找到合格替换源 |", flush=True)
            continue
        previous = [url for url in (cloud.get("previous") or []) if url != cloud["url"]]
        previous.append(cloud["url"])
        cloud["previous"] = previous[-5:]
        cloud["url"] = replacement
        changed = True
        print(f"| {remarks} | - | - | - | 已切换到 {replacement} |", flush=True)

    if changed:
        manifest["updated"] = datetime.date.today().isoformat()
        MANIFEST.write_text(
            json.dumps(manifest, ensure_ascii=False, indent=2) + "\n",
            encoding="utf-8",
        )
    print(f"\nchanged={str(changed).lower()}", flush=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())
