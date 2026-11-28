"""Audit exactly the tracked/staged public Core repository before publishing."""
from pathlib import Path
import hashlib,json,re,subprocess,zipfile
root=Path(__file__).resolve().parents[1]
paths=subprocess.check_output(['git','-c','safe.directory='+root.as_posix(),'ls-files','-z'],cwd=root).decode().strip('\0').split('\0')
assert paths and paths[0], 'No staged files to audit'
for name in paths:
 p=Path(name)
 assert not name.startswith(('packs/','build/','.tooling/','private/','secrets/')),name
 assert p.suffix.lower() not in ('.log','.key','.pem','.pfx','.p12','.keystore','.ac','.fbx'),name
 if p.suffix.lower()=='.blend':assert name=='core/Contents/mods/VehicleSystemsCore/common/source-ground-cart/AmmoCart.blend',name
 if p.suffix.lower()=='.x':assert name.startswith('core/Contents/mods/VehicleSystemsCore/42/media/models_X/VSC_AmmoCart') or name in {'core/Contents/mods/VehicleSystemsCore/42/media/models_X/VSC_Parachute.x','core/Contents/mods/VehicleSystemsCore/42/media/models_X/VSC_DetachedRoot.x','core/Contents/mods/VehicleSystemsCore/42/media/models_X/VSC_AccessCard.x','core/Contents/mods/VehicleSystemsCore/42/media/models_X/VSC_IRFlare.x','core/Contents/mods/VehicleSystemsCore/42/media/models_X/VSC_FlareCassette.x'},'Unexpected mesh in public Core'
 if p.suffix in ('.lua','.java','.md','.ps1','.cs','.json','.info','.py'):
  data=(root/p).read_text(encoding='utf-8')
  assert not re.search(r'[A-Za-z]:[\\/]Users[\\/][^<>\s]+',data),'Personal absolute path in '+name
  assert not re.search(r'gh[pousr]_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----',data),'Credential marker in '+name
jar=root/'bridge/Contents/mods/AcesJavaBridge/42/media/java/ProjectAcesRender.jar'
manifest=json.loads((root/'bridge/Contents/mods/AcesJavaBridge/common/render-build.json').read_text())
assert hashlib.sha256(jar.read_bytes()).hexdigest()==manifest['jarSha256']
for name,want in manifest['sources'].items():
 data=(root/'bridge/Contents/mods/AcesJavaBridge/common/java/vsc/render'/name).read_bytes()
 if manifest.get('sourceHashNormalization')=='LF':data=data.replace(b'\r\n',b'\n')
 assert hashlib.sha256(data).hexdigest()==want,name
with zipfile.ZipFile(jar) as z:
 assert all(n.startswith(('META-INF/','vsc/')) for n in z.namelist()),'Unexpected JAR payload'
print('PASS public repository audit:',len(paths),'tracked files; licensed shared cart, no aircraft pack/runtime paths/credential markers; Bridge source and JAR hashes match')
