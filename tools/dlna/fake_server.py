"""A stand-in DLNA media server, for testing QuestTube's :dlna client and the headset without a real one.

It serves the video files in one folder: it answers a network search (SSDP), serves a device description,
answers Browse for a folder named "Videos" (FOLDER, with its subfolders as folders inside it), and serves each
file with byte ranges, so a player can seek. Like many real servers it gives a file's size and nothing about
its picture. Python's standard library only. It listens only while it runs and writes nothing.

    python tools/dlna/fake_server.py FOLDER --address THIS_PC_LAN_ADDRESS [--port 8200] [--no-ssdp] [--many N]

--many N adds a second folder, "Many", of N entries that all play FOLDER's first file: a large folder to page through.

--address is this PC's address on the network the headset is on. Windows Firewall must let Python accept
connections on that network (UDP 1900 for the search, TCP for the rest); if the headset finds nothing,
that is the first thing to look at. "Add a server by its address" on the headset does not need the multicast half.
"""

import argparse
import html
import os
import re
import socket
import struct
import sys
import threading
import urllib.parse
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

ST = "urn:schemas-upnp-org:device:MediaServer:1"
UDN = "uuid:5175e574-7562-4c61-6e2d-66616b653031"
TYPE = "urn:schemas-upnp-org:service:ContentDirectory:1"
MIME = {".mp4": "video/mp4", ".m4v": "video/mp4", ".mkv": "video/x-matroska", ".webm": "video/webm",
        ".ts": "video/mp2t", ".mov": "video/quicktime", ".avi": "video/x-msvideo"}


def is_video(name):
    return os.path.splitext(name)[1].lower() in MIME


def listing(folder, rel):
    """The subfolders and video files of one folder, as paths relative to the served folder, each sorted by name."""
    here = os.path.join(folder, rel) if rel else folder
    names = sorted(os.listdir(here), key=str.lower)
    join = lambda n: (rel + "/" + n) if rel else n
    dirs = [join(n) for n in names if os.path.isdir(os.path.join(here, n))]
    files = [join(n) for n in names if is_video(n) and os.path.isfile(os.path.join(here, n))]
    return dirs, files


def inside(folder, rel):
    """The real path of a relative one, or None when it would leave the served folder."""
    root = os.path.realpath(folder)
    path = os.path.realpath(os.path.join(root, rel))
    return path if path == root or path.startswith(root + os.sep) else None


def didl(entries):
    return ('<DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" '
            'xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/">'
            + "".join(entries) + "</DIDL-Lite>")


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"
    folder = "."
    base = ""
    many = 0

    def log_message(self, fmt, *args):
        sys.stderr.write("  http %s %s\n" % (self.client_address[0], fmt % args))

    def send(self, code, body, kind="text/xml; charset=utf-8"):
        data = body.encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", kind)
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def item(self, oid, parent, title, rel):
        path = os.path.join(self.folder, rel)
        mime = MIME[os.path.splitext(rel)[1].lower()]
        return ('<item id="%s" parentID="%s" restricted="1"><dc:title>%s</dc:title>'
                '<upnp:class>object.item.videoItem</upnp:class>'
                '<res protocolInfo="http-get:*:%s:DLNA.ORG_OP=01;DLNA.ORG_CI=0" size="%d">%s/media/%s</res></item>'
                % (html.escape(oid, True), html.escape(parent, True), html.escape(title), mime, os.path.getsize(path),
                   self.base, urllib.parse.quote(rel)))

    def file_item(self, rel):
        parent = "d:" + os.path.dirname(rel) if "/" in rel else "videos"
        return self.item("f:" + rel, parent, os.path.splitext(os.path.basename(rel))[0], rel)

    def container(self, oid, parent, title, count):
        return ('<container id="%s" parentID="%s" restricted="1" childCount="%d"><dc:title>%s</dc:title>'
                "<upnp:class>object.container.storageFolder</upnp:class></container>"
                % (html.escape(oid, True), html.escape(parent, True), count, html.escape(title)))

    def dir_container(self, rel):
        dirs, files = listing(self.folder, rel)
        if not rel:
            return self.container("videos", "0", "Videos", len(dirs) + len(files))
        parent = "d:" + os.path.dirname(rel) if "/" in rel else "videos"
        return self.container("d:" + rel, parent, os.path.basename(rel), len(dirs) + len(files))

    def do_GET(self):
        if self.path == "/desc.xml":
            return self.send(200, '<?xml version="1.0"?><root xmlns="urn:schemas-upnp-org:device-1-0">'
                             "<specVersion><major>1</major><minor>0</minor></specVersion><device>"
                             "<deviceType>%s</deviceType><friendlyName>QuestTube test server</friendlyName>"
                             "<manufacturer>QuestTube</manufacturer><modelName>fake_server.py</modelName><UDN>%s</UDN>"
                             "<serviceList><service><serviceType>%s</serviceType>"
                             "<serviceId>urn:upnp-org:serviceId:ContentDirectory</serviceId>"
                             "<SCPDURL>/cd/scpd.xml</SCPDURL><controlURL>/cd/control</controlURL>"
                             "<eventSubURL>/cd/events</eventSubURL></service></serviceList></device></root>" % (ST, UDN, TYPE))
        rel = urllib.parse.unquote(self.path[len("/media/"):]) if self.path.startswith("/media/") else None
        path = inside(self.folder, rel) if rel else None
        if not path or not is_video(path) or not os.path.isfile(path):
            return self.send(404, "", "text/plain")
        size = os.path.getsize(path)
        start, end = 0, size - 1
        rng = re.fullmatch(r"bytes=(\d*)-(\d*)", self.headers.get("Range", ""))
        if rng and (rng.group(1) or rng.group(2)):
            if rng.group(1):
                start = int(rng.group(1))
                end = min(int(rng.group(2)), size - 1) if rng.group(2) else size - 1
            else:
                start = max(size - int(rng.group(2)), 0)
            if start > end or start >= size:
                self.send_response(416)
                self.send_header("Content-Range", "bytes */%d" % size)
                self.send_header("Content-Length", "0")
                self.end_headers()
                return
            self.send_response(206)
            self.send_header("Content-Range", "bytes %d-%d/%d" % (start, end, size))
        else:
            self.send_response(200)
        self.send_header("Content-Type", MIME[os.path.splitext(path)[1].lower()])
        self.send_header("Accept-Ranges", "bytes")
        self.send_header("Content-Length", str(end - start + 1))
        self.end_headers()
        left = end - start + 1
        try:
            with open(path, "rb") as f:
                f.seek(start)
                while left > 0:
                    chunk = f.read(min(1 << 16, left))
                    if not chunk:
                        break
                    self.wfile.write(chunk)
                    left -= len(chunk)
        except (ConnectionError, OSError):
            pass  # the player closed the connection to seek

    def children(self, oid):
        """A folder's entries as functions that write them, so a page of a large folder writes only its own."""
        if oid == "0":
            top = [lambda: self.dir_container("")]
            if self.many:
                top.append(lambda: self.container("many", "0", "Many", self.many))
            return top
        if oid == "many" and self.many:
            first = self.first
            return [(lambda n=n: self.item("many-%d" % n, "many", "Entry %04d" % n, first)) for n in range(1, self.many + 1)]
        rel = "" if oid == "videos" else oid[2:] if oid.startswith("d:") else None
        if rel is None or not inside(self.folder, rel) or not os.path.isdir(os.path.join(self.folder, rel)):
            return None
        dirs, files = listing(self.folder, rel)
        return [(lambda d=d: self.dir_container(d)) for d in dirs] + [(lambda f=f: self.file_item(f)) for f in files]

    def one(self, oid):
        """One entry's own description, for BrowseMetadata."""
        if oid == "videos":
            return self.dir_container("")
        if oid == "many" and self.many:
            return self.container("many", "0", "Many", self.many)
        m = re.fullmatch(r"many-(\d+)", oid)
        if m and self.many and 1 <= int(m.group(1)) <= self.many:
            return self.item(oid, "many", "Entry %04d" % int(m.group(1)), self.first)
        rel = oid[2:]
        path = inside(self.folder, rel) if oid[:2] in ("d:", "f:") and rel else None
        if path and oid.startswith("d:") and os.path.isdir(path):
            return self.dir_container(rel)
        if path and oid.startswith("f:") and is_video(path) and os.path.isfile(path):
            return self.file_item(rel)
        return None

    def do_POST(self):
        if self.path != "/cd/control":
            return self.send(404, "", "text/plain")
        body = self.rfile.read(int(self.headers.get("Content-Length", "0"))).decode("utf-8", "replace")

        def field(name, default):
            m = re.search(r"<%s>(.*?)</%s>" % (name, name), body, re.S)
            return html.unescape(m.group(1)) if m else default

        oid, metadata = field("ObjectID", "0"), "BrowseMetadata" in body
        start, count = int(field("StartingIndex", "0")), int(field("RequestedCount", "0"))
        entries = total = None
        if metadata:
            found = self.one(oid)
            if found is not None:
                entries, total = [found], 1
        else:
            all_children = self.children(oid)
            if all_children is not None:
                page = all_children[start:start + count] if count else all_children[start:]
                entries, total = [write() for write in page], len(all_children)
        if entries is None:
            return self.send(500, '<?xml version="1.0"?><s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/">'
                             "<s:Body><s:Fault><faultcode>s:Client</faultcode><faultstring>UPnPError</faultstring><detail>"
                             '<UPnPError xmlns="urn:schemas-upnp-org:control-1-0"><errorCode>701</errorCode>'
                             "<errorDescription>No such object</errorDescription></UPnPError></detail></s:Fault></s:Body></s:Envelope>")
        self.send(200, '<?xml version="1.0"?><s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/"><s:Body>'
                  '<u:BrowseResponse xmlns:u="%s"><Result>%s</Result><NumberReturned>%d</NumberReturned>'
                  "<TotalMatches>%d</TotalMatches><UpdateID>1</UpdateID></u:BrowseResponse></s:Body></s:Envelope>"
                  % (TYPE, html.escape(didl(entries)), len(entries), total))


def ssdp(address, location):
    """Answers searches for media servers, each answer sent straight back to whoever asked."""
    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM, socket.IPPROTO_UDP)
    s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    s.bind(("", 1900))
    s.setsockopt(socket.IPPROTO_IP, socket.IP_ADD_MEMBERSHIP, struct.pack("4s4s", socket.inet_aton("239.255.255.250"), socket.inet_aton(address)))
    while True:
        data, who = s.recvfrom(4096)
        text = data.decode("utf-8", "replace")
        if not text.startswith("M-SEARCH"):
            continue
        m = re.search(r"^ST:\s*(.+?)\s*$", text, re.M | re.I)
        st = m.group(1) if m else ""
        if st not in (ST, "ssdp:all", "upnp:rootdevice"):
            continue
        sys.stderr.write("  ssdp search from %s\n" % who[0])
        reply = ("HTTP/1.1 200 OK\r\nCACHE-CONTROL: max-age=1800\r\nEXT:\r\nLOCATION: %s\r\n"
                 "SERVER: Python UPnP/1.0 QuestTubeFake/1\r\nST: %s\r\nUSN: %s::%s\r\n\r\n" % (location, ST, UDN, ST))
        s.sendto(reply.encode("ascii"), who)


def main():
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("folder")
    p.add_argument("--address", required=True, help="this PC's address on the headset's network")
    p.add_argument("--port", type=int, default=8200)
    p.add_argument("--no-ssdp", action="store_true", help="do not answer searches (find it by address instead)")
    p.add_argument("--many", type=int, default=0, help="add a folder of this many entries, all playing the first file")
    a = p.parse_args()
    Handler.folder = a.folder
    Handler.base = "http://%s:%d" % (a.address, a.port)
    found = [os.path.relpath(os.path.join(d, n), a.folder).replace(os.sep, "/")
             for d, _, names in os.walk(a.folder) for n in sorted(names) if is_video(n)]
    if not found:
        sys.exit("no video files in that folder")
    Handler.many, Handler.first = a.many, sorted(found, key=lambda r: (r.count("/"), r.lower()))[0]
    if not a.no_ssdp:
        threading.Thread(target=ssdp, args=(a.address, Handler.base + "/desc.xml"), daemon=True).start()
    print("serving %d video(s) at %s/desc.xml%s" % (len(found), Handler.base, "" if a.no_ssdp else ", answering searches on UDP 1900"), flush=True)
    ThreadingHTTPServer((a.address, a.port), Handler).serve_forever()


if __name__ == "__main__":
    main()
