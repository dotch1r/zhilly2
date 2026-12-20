from pathlib import Path
import json,hashlib
bd=Path("build")
image=(bd/"merged-binary.bin").read_bytes()
files=json.loads((bd/"flasher_args.json").read_text())["flash_files"]
parts={int(k,0):bd/v for k,v in files.items()}
required={0,0x8000,0xd000,0x20000}
if not required.issubset(parts) or len(image)>16*1024*1024:
    raise ValueError(f"Unexpected map or image size {parts}, {len(image)}")
end=0
for offset,p in sorted(parts.items()):
    raw=p.read_bytes()
    if not raw or offset<end or len(image)<offset+len(raw):
        raise ValueError(f"Invalid partition {p}")
    # esptool can adjust the bootloader flash header and its final digest.
    if offset==0:
        if image[0]!=0xe9 or image[4:len(raw)-32]!=raw[4:-32]:
            raise ValueError("Bootloader mismatch")
    elif image[offset:offset+len(raw)]!=raw:
        raise ValueError(f"Mismatched partition {p}")
    end=offset+len(raw)
if image[0x20000]!=0xe9 or len(image)>0x410000:
    raise ValueError("App or asset check failed")
print("SHA256",hashlib.sha256(image).hexdigest())
Path('Nexus-Voice-V2-0x0.bin').write_bytes(image)
