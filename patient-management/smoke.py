"""Run against your own isolated lab with Python 3. Never point at production."""
import argparse, json, os, subprocess, time, uuid
from urllib.request import Request, urlopen
from urllib.error import HTTPError
base = os.environ.get("BASE_URL", "http://127.0.0.1:4004").rstrip("/")
def call(method, path, expected=200, data=None, token=None):
    headers = {"Content-Type":"application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    req = Request(base+path, None if data is None else json.dumps(data).encode(), headers, method=method)
    try:
        with urlopen(req, timeout=80) as r:
            status, raw = r.status, r.read()
    except HTTPError as e:
        status, raw = e.code, e.read()
    print(method, path, status)
    if status != expected:
        raise RuntimeError(f"Expected {expected}, received {status}. Inspect the service logs.")
    return json.loads(raw) if raw and status==200 else None

def check(ok):
    if not ok:
        raise AssertionError("Unexpected response. Inspect the previous step.")

def compose(*args):
    return subprocess.check_output(["docker", "compose", *args], text=True, timeout=120)

def wait_for(path):
    for _ in range(90):
        try:
            with urlopen(base + path, timeout=3) as r:
                if r.status == 200:
                    return
        except OSError:
            pass
        time.sleep(2)
    raise RuntimeError("Service did not become ready for " + path)

def verify_delivery(key):
    services = {"billing-service": "Billing simulation", "analytics-service": "PATIENT_CREATED"}
    for service, event in services.items():
        marker = event + " patientId=" + key
        for _ in range(30):
            logs = compose("logs", "--no-color", "--tail=500", service)
            if marker in logs:
                check(logs.count(marker) == 1)
                print(service, marker)
                break
            time.sleep(1)
        else:
            raise RuntimeError("Missing " + marker + " in " + service)

parser = argparse.ArgumentParser()
parser.add_argument("--compose", action="store_true",
                    help="Also inspect local logs and restart the patient service and its database")
args = parser.parse_args()
if args.compose and base not in {"http://127.0.0.1:4004", "http://localhost:4004"}:
    parser.error("--compose only supports the local gateway")
if args.compose:
    for route in ["/ready", "/api-docs/auth", "/api-docs/patients"]:
        wait_for(route)

path = "/api/patients"
call("GET",path,401)
call("GET",path,401,token="invalid")
login = {"email":"testuser@test.com","password":"password123"}
call("POST","/auth/login",401,dict(login,password="incorrect"))
token = call("POST","/auth/login",data=login)["token"]
call("GET","/auth/validate",token=token)
check("paths" in call("GET","/api-docs/patients"))
check("paths" in call("GET","/api-docs/auth"))
check(isinstance(call("GET",path,token=token),list))
user = dict(name="Demo Patient",address="1 Demo Road",dateOfBirth="1999-03-08",
            email="demo-"+uuid.uuid4().hex+"@example.com")
print("Synthetic email for recovery", user["email"])
call("POST",path,400,user,token)
payload = dict(user,registeredDate="2025-01-01")
created = call("POST",path,200,payload,token)
key = str(uuid.UUID(created["id"]))
print("Look for patientId="+key+" in billing and analytics logs.")
check("registeredDate" not in created and created["email"] == user["email"])
call("POST",path,400,payload,token)
one = path+"/"+key
edited = call("PUT",one,200,dict(user,name="Updated Demo"),token)
check(edited["name"] == "Updated Demo" and edited["id"] == key)
if args.compose:
    verify_delivery(key)
    compose("restart", "patient-service-db")
    compose("restart", "patient-service")
    wait_for("/api-docs/patients")
    check(edited in call("GET", path, token=token))
    print("Updated patient survived restart")
call("DELETE",one,204,token=token)
check(all(p["id"]!=key for p in call("GET",path,token=token)))
print("Compose checks passed." if args.compose else "HTTP checks passed. Verify both downstream logs separately.")
