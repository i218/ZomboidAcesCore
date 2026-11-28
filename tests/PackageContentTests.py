"""Verify runtime/source separation without losing repository originals."""
import unittest,tempfile,importlib.util
from pathlib import Path
spec=importlib.util.spec_from_file_location('content',Path(__file__).resolve().parents[1]/'tools/package_content.py')
c=importlib.util.module_from_spec(spec);spec.loader.exec_module(c)
class Content(unittest.TestCase):
 def test_lossless_layout_and_determinism(self):
  with tempfile.TemporaryDirectory() as tmp:
   base=Path(tmp);root=base/'mod'
   files={'42/media/models/A.txt':b'legacy','42/media/models_X/A.x':b'original x','42/media/models/Only.txt':b'needed fallback','common/source-tools/export.py':b'source','common/source-flightgear/COPYING':b'licence','common/THIRD-PARTY-NOTICES.md':b'notice','42/media/textures/Atlas.png':b'original texture'}
   for name,data in files.items():p=root/name;p.parent.mkdir(parents=True,exist_ok=True);p.write_bytes(data)
   runtime=['42/media/models_X/A.x','42/media/models/Only.txt','42/media/textures/Atlas.png']
   a=c.distribution(root,files,base/'a',runtime);b=c.distribution(root,files,base/'b',runtime)
   self.assertNotIn('42/media/models/A.txt',a);self.assertIn('42/media/models/Only.txt',a)
   self.assertEqual(b'licence' in a['common/info.license'].read_bytes(),True)
   self.assertNotIn(c.ARCHIVE,a);self.assertNotIn(c.NOTICE,a)
   self.assertEqual(set(a),set(b))
   self.assertEqual(a['42/media/models_X/A.x'].read_bytes(),b'original x')
   self.assertEqual((root/'common/source-tools/export.py').read_bytes(),b'source')
   self.assertEqual(len(list(root.rglob('A.txt'))),1)
   with self.assertRaisesRegex(ValueError,'Missing approved'):
    c.distribution(root,files,base/'a',['42/media/textures/Missing.png'])
 def test_open_workshop_folder_can_remove_only_source_files(self):
  from unittest.mock import patch
  spec=importlib.util.spec_from_file_location('builder',Path(__file__).resolve().parents[1]/'build-workshop.py');builder=importlib.util.module_from_spec(spec);spec.loader.exec_module(builder)
  with tempfile.TemporaryDirectory() as tmp:
   root=Path(tmp);target=root/'target';source=root/'source';backup=root/'backup'
   runtime='Contents/mods/Example/42/media/scripts/data.txt';java='Contents/mods/Example/common/java/Example.java'
   for base,name,data in [(target,runtime,b'old'),(target,java,b'original source'),(source,runtime,b'new')]:
    p=base/name;p.parent.mkdir(parents=True,exist_ok=True);p.write_bytes(data)
   builder.replace_open_target(source,target,backup)
   self.assertEqual((target/runtime).read_bytes(),b'new');self.assertFalse((target/java).exists());self.assertEqual((backup/java).read_bytes(),b'original source')
   # Removing runtime assets through the open-folder fallback is still forbidden.
   with self.assertRaises(AssertionError):builder.replace_open_target(root/'empty',target,root/'second-backup')
if __name__=='__main__':unittest.main()
