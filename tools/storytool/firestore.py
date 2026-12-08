"""The studio's Firestore collections (docs/studio.md: `corrections`, `notes`, `drafts`) over Firestore's REST API, with the
owner's gcloud login (the security rules don't apply to it), or the emulator's when FIRESTORE_EMULATOR_HOST is set. No
key in the repo."""
import json
import os
import shutil
import ssl
import subprocess
import urllib.error
import urllib.request
from datetime import datetime, timezone

import certifi

PROJECT = "tale-time-b537d"


def decode(value: dict):
    """A Firestore REST value as plain Python."""
    if "mapValue" in value:
        return {k: decode(v) for k, v in value["mapValue"].get("fields", {}).items()}
    if "arrayValue" in value:
        return [decode(v) for v in value["arrayValue"].get("values", [])]
    if "integerValue" in value:
        return int(value["integerValue"])
    for kind in ("stringValue", "timestampValue", "booleanValue", "doubleValue"):
        if kind in value:
            return value[kind]
    return None


def encode(value) -> dict:
    """Plain Python as a Firestore REST value."""
    if value is None:
        return {"nullValue": None}
    if isinstance(value, bool):
        return {"booleanValue": value}
    if isinstance(value, int):
        return {"integerValue": str(value)}
    if isinstance(value, float):
        return {"doubleValue": value}
    if isinstance(value, str):
        return {"stringValue": value}
    if isinstance(value, (list, tuple)):
        return {"arrayValue": {"values": [encode(v) for v in value]}}
    if isinstance(value, dict):
        return {"mapValue": {"fields": {str(k): encode(v) for k, v in value.items()}}}
    raise TypeError(f"can't store a {type(value).__name__} in Firestore")


def now() -> dict:
    """The current time as a Firestore REST timestamp."""
    return {"timestampValue": datetime.now(timezone.utc).isoformat(timespec="seconds").replace("+00:00", "Z")}


def fields(doc: dict) -> dict:
    """A REST document's fields as plain Python, with its id as `id`."""
    return {"id": doc["name"].rsplit("/", 1)[-1], **{k: decode(v) for k, v in doc.get("fields", {}).items()}}


class Firestore:
    def __init__(self, project: str = PROJECT):
        emulator = os.environ.get("FIRESTORE_EMULATOR_HOST")
        root = f"http://{emulator}" if emulator else "https://firestore.googleapis.com"
        self.base = f"{root}/v1/projects/{project}/databases/(default)/documents"
        self.project = project
        self.emulator = bool(emulator)
        self._token = None

    def _headers(self) -> dict:
        if self.emulator:
            return {"Authorization": "Bearer owner", "Content-Type": "application/json"}
        if self._token is None:
            if not shutil.which("gcloud"):
                raise SystemExit("`gcloud` isn't installed or isn't on the PATH (and needs `gcloud auth login`).")
            self._token = subprocess.run(["gcloud", "auth", "print-access-token"], capture_output=True, text=True,
                                         check=True).stdout.strip()
        return {"Authorization": f"Bearer {self._token}", "x-goog-user-project": self.project,
                "Content-Type": "application/json"}

    def _call(self, method: str, url: str, body: dict | None = None):
        request = urllib.request.Request(url, method=method, headers=self._headers(),
                                         data=json.dumps(body).encode() if body is not None else None)
        # certifi's roots: a python.org Python on macOS has none of its own.
        context = None if self.emulator else ssl.create_default_context(cafile=certifi.where())
        try:
            with urllib.request.urlopen(request, timeout=30, context=context) as response:
                return json.loads(response.read() or b"null")
        except urllib.error.HTTPError as e:
            raise SystemExit(f"Firestore said {e.code}: {e.read().decode(errors='replace')[:300]}") from None
        except urllib.error.URLError as e:
            raise SystemExit(f"Couldn't reach Firestore: {e.reason}") from None

    def patch(self, collection: str, doc_id: str, values: dict) -> None:
        """Sets these fields of an existing document (plain Python, or REST values for timestamps); a field given as
        None is deleted."""
        mask = "&".join(f"updateMask.fieldPaths={name}" for name in values)
        body = {name: v if isinstance(v, dict) and len(v) == 1 and "timestampValue" in v else encode(v)
                for name, v in values.items() if v is not None}
        self._call("PATCH", f"{self.base}/{collection}/{doc_id}?{mask}&currentDocument.exists=true", {"fields": body})

    def delete(self, collection: str, doc_id: str) -> None:
        """Deletes a document that exists."""
        self._call("DELETE", f"{self.base}/{collection}/{doc_id}?currentDocument.exists=true")

    def query(self, collection: str, equals: tuple[str, str] | None = None) -> list[dict]:
        """Every document of a collection (or those whose field equals a string), as REST documents."""
        q = {"from": [{"collectionId": collection}]}
        if equals:
            q["where"] = {"fieldFilter": {"field": {"fieldPath": equals[0]}, "op": "EQUAL",
                                          "value": {"stringValue": equals[1]}}}
        rows = self._call("POST", f"{self.base}:runQuery", {"structuredQuery": q}) or []
        return [row["document"] for row in rows if "document" in row]
