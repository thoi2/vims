import gzip, base64

def gz_str(data: str) -> str:
    return base64.b64encode(gzip.compress(data.encode())).decode()

def ungz_str(data: str) -> str:
    return gzip.decompress(base64.b64decode(data)).decode()
