"""Create private development secrets once, without replacing an existing file."""
import base64
import os
import secrets

key = base64.b64encode(secrets.token_bytes(32)).decode()
try:
    fd = os.open(".env", os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
except FileExistsError:
    raise SystemExit(".env already exists. Reuse it with existing database volumes.")
with os.fdopen(fd, "w") as f:
    f.write(f"JWT_SECRET={key}\nDB_PASSWORD={secrets.token_hex(20)}\n")
print("Created local .env. Keep private and reuse it for existing database volumes.")
