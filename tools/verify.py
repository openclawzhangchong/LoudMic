import sys
import zipfile

apk = sys.argv[1]
z = zipfile.ZipFile(apk)
print("entries:", len(z.namelist()))
for name in ("AndroidManifest.xml", "resources.arsc", "classes.dex"):
    i = z.getinfo(name)
    print("  %-22s size=%-6d compress=%d" % (name, i.file_size, i.compress_type))
print("zip integrity:", "OK" if z.testzip() is None else "BAD")
dex = z.read("classes.dex")
print("dex:", dex[:8])
print("MainActivity in dex:", b"Lcom/loudmic/app/MainActivity;" in dex)
print("LevelView in dex:", b"Lcom/loudmic/app/LevelView;" in dex)
arsc = z.read("resources.arsc")
print("app_name in resources:", "随身麦克风".encode("utf-8") in arsc)
