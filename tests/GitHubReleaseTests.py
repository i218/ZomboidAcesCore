"""Push batches, exact-head archives and idempotent publication without network."""
import hashlib, importlib.util, json, os, subprocess, tempfile, unittest, zipfile
from pathlib import Path
from unittest.mock import patch
spec=importlib.util.spec_from_file_location('release',Path(__file__).resolve().parents[1]/'tools/github-release.py')
r=importlib.util.module_from_spec(spec);spec.loader.exec_module(r)

class Releases(unittest.TestCase):
 def test_explicit_cumulative_notes_replace_repeated_version_notes(self):
  (self.root/'release-notes/batch-2-4.txt').write_text('[h1]Combined changes[/h1]\n[list]\n[*]One grouped summary.\n[/list]')
  text=r.notes(self.before,self.head,'1.0.4')
  self.assertIn('Combined changes',text);self.assertEqual(text.count('One grouped summary.'),1);self.assertNotIn('Version 2',text)
 def setUp(self):
  self.tmp=tempfile.TemporaryDirectory();self.root=Path(self.tmp.name);self.original=r.ROOT;r.ROOT=self.root
  self.git('init','-q');self.git('config','user.email','test@example.invalid');self.git('config','user.name','Release test')
  (self.root/'workshop').mkdir();(self.root/'release-notes').mkdir()
  (self.root/'workshop/package.json').write_text(json.dumps({'folder':'Example','mods':{'Example':'mod'}}))
  self.layout={'Example':{'runtime':['42/mod.info','common/mod.info'],'source':[]}}
  (self.root/'workshop/release-files.json').write_text(json.dumps(self.layout))
  for folder in ['42','common']:(self.root/'mod'/folder).mkdir(parents=True)
  (self.root/'private.txt').write_text('must never be packaged')
  self.save(1);self.before=self.git('rev-parse','HEAD')
  for version in [2,3,4]:self.save(version)
  self.head=self.git('rev-parse','HEAD')
 def tearDown(self):r.ROOT=self.original;self.tmp.cleanup()
 def git(self,*args):return subprocess.check_output(['git','-C',str(self.root),*args]).decode().strip()
 def save(self,n):
  for folder in ['42','common']:(self.root/'mod'/folder/'mod.info').write_text('name=Example\nmodversion=1.0.'+str(n)+'\n')
  (self.root/'release-notes'/('1.0.'+str(n)+'.txt')).write_text('[h1]Version '+str(n)+'[/h1]\n[list]\n[*]Change '+str(n)+'\n[/list]\n')
  self.git('add','.');self.git('commit','-qm','Version '+str(n))
 def test_sources_are_separate_from_runtime(self):
  folder=self.root/'mod/common/source-tools';folder.mkdir(parents=True);(folder/'export.py').write_bytes(b'editable source')
  self.layout['Example']['source'].append('common/source-tools/export.py')
  (self.root/'workshop/release-files.json').write_text(json.dumps(self.layout))
  (folder/'draft.py').write_bytes(b'unapproved working script')
  media=self.root/'mod/42/media/ui';media.mkdir(parents=True);(media/'notes.json').write_text('{}')
  self.git('add','.');self.git('commit','-qm','Source fixture');head=self.git('rev-parse','HEAD')
  result=r.package(self.before,head)
  with zipfile.ZipFile(result['assets'][0]) as z:
   self.assertNotIn('Contents/mods/Example/common/source-tools/export.py',z.namelist())
   self.assertNotIn('Contents/mods/Example/42/media/ui/notes.json',z.namelist())
   self.assertFalse(any(n.endswith(('.tar.gz','SOURCE-ASSETS.txt')) for n in z.namelist()))
  with zipfile.ZipFile(result['assets'][1]) as z:
   self.assertEqual(z.read('mod/common/source-tools/export.py'),b'editable source')
   self.assertNotIn('mod/common/source-tools/draft.py',z.namelist())
   self.assertNotIn('mod/42/media/ui/notes.json',z.namelist())
   self.assertIn('workshop/package.json',z.namelist())
 def test_three_commits_one_archive_at_head(self):
  result=r.package(self.before,self.head)
  self.assertEqual(result['commit'],self.head);self.assertEqual(result['tag'],'v1.0.4-'+self.head[:12])
  self.assertEqual(len(list((self.root/'build/github-release').glob('*/*.zip'))),2)
  with zipfile.ZipFile(result['assets'][0]) as z:
   self.assertEqual(set(z.namelist()),{'Contents/mods/Example/42/mod.info','Contents/mods/Example/common/mod.info','Contents/mods/Example/common/info.license'})
   self.assertIn(b'1.0.4',z.read('Contents/mods/Example/42/mod.info'))
  self.assertNotEqual(result['sourceCommit'],self.head)
  self.assertNotIn('private.txt',self.git('ls-tree','-r','--name-only',result['sourceCommit']).splitlines())
  self.assertEqual(self.git('rev-list','--count',result['sourceCommit']),'1')
  notes=Path(result['notes']).read_text();self.assertIn('# Version 2',notes);self.assertIn('# Version 3',notes);self.assertIn('# Version 4',notes);self.assertNotIn('Version 1',notes);self.assertNotIn('[*]',notes)
  digest=hashlib.sha256(Path(result['assets'][0]).read_bytes()).digest()
  again=r.package(self.before,self.head);self.assertEqual(digest,hashlib.sha256(Path(again['assets'][0]).read_bytes()).digest())
 def test_published_baseline_is_not_repeated(self):
  (self.root/'workshop/steam-baseline.json').write_text(json.dumps({'lastPublishedVersion':'1.0.3'}))
  result=r.package(self.before,self.head);notes=Path(result['notes']).read_text()
  self.assertIn('Version 4',notes);self.assertNotIn('Version 3',notes);self.assertNotIn('Version 2',notes)
 def test_wrong_head_rejected(self):
  with self.assertRaises(ValueError):r.package(self.before,self.before)
 def test_branch_creation_uses_current_notes(self):
  result=r.package('0'*40,self.head);self.assertIn('Version 4',Path(result['notes']).read_text())
 def test_publish_only_one_draft_and_exact_target(self):
  result=r.package(self.before,self.head);calls=[]
  def fake(*args,check=True):
   calls.append(args)
   if args[:2]==('release','view'):return subprocess.CompletedProcess(args,1,'','not found')
   if args[:1]==('api',):return subprocess.CompletedProcess(args,0,self.head+'\n','')
   return subprocess.CompletedProcess(args,0,'','')
  with patch.dict(os.environ,{'GITHUB_REPOSITORY':'owner/repo'}),patch.object(r,'gh',side_effect=fake),patch.object(r,'push_source_tag'):r.publish(result)
  creates=[c for c in calls if c[:2]==('release','create')];self.assertEqual(len(creates),1);self.assertIn('--draft',creates[0]);self.assertEqual(creates[0][creates[0].index('--target')+1],result['sourceCommit'])
  self.assertEqual(len([c for c in calls if c[:2]==('release','upload')]),1)
 def test_rerun_published_head_is_noop_and_collision_fails(self):
  result=r.package(self.before,self.head);calls=[]
  def fake(*args,check=True):
   calls.append(args)
   value={'isDraft':False,'assets':[{'name':Path(p).name} for p in result['assets']]} if args[:2]==('release','view') else {'object':{'type':'commit','sha':result['sourceCommit']}}
   return subprocess.CompletedProcess(args,0,json.dumps(value),'')
  with patch.dict(os.environ,{'GITHUB_REPOSITORY':'owner/repo'}),patch.object(r,'gh',side_effect=fake),patch.object(r,'push_source_tag'):r.publish(result)
  self.assertEqual(len(calls),2)
  def wrong(*args,check=True):
   value={'isDraft':True,'assets':[]} if args[:2]==('release','view') else {'object':{'type':'commit','sha':self.before}}
   return subprocess.CompletedProcess(args,0,json.dumps(value),'')
  with patch.dict(os.environ,{'GITHUB_REPOSITORY':'owner/repo'}),patch.object(r,'gh',side_effect=wrong),self.assertRaises(ValueError):r.publish(result)
 def test_older_completed_push_is_not_latest(self):
  result=r.package(self.before,self.head);calls=[]
  def fake(*args,check=True):
   calls.append(args)
   if args[:2]==('release','view'):value=json.dumps({'isDraft':True,'assets':[]})
   elif args[:1]==('api',) and '/git/ref/' in args[1]:value=json.dumps({'object':{'type':'commit','sha':result['sourceCommit']}})
   elif args[:1]==('api',):value='f'*40
   else:value=''
   return subprocess.CompletedProcess(args,0,value,'')
  with patch.dict(os.environ,{'GITHUB_REPOSITORY':'owner/repo'}),patch.object(r,'gh',side_effect=fake),patch.object(r,'push_source_tag'):r.publish(result)
  edit=next(c for c in calls if c[:2]==('release','edit'));self.assertIn('--latest=false',edit);self.assertFalse(any(c[:2]==('release','create') for c in calls))
 def test_current_cumulative_notes_are_not_joined_with_old_versions(self):
  config=self.root/'workshop/package.json';data=json.loads(config.read_text());data['cumulativeReleaseNotes']=True;config.write_text(json.dumps(data))
  text=r.notes(self.before,self.head,'1.0.4');self.assertIn('Version 4',text);self.assertNotIn('Version 3',text);self.assertNotIn('Version 2',text)
 def test_retirement_verifies_new_assets_before_deleting_and_handles_pages(self):
  result=r.package(self.before,self.head);(self.root/'workshop/release-policy.json').write_text(json.dumps({'retireOlderAtVersion':result['version']}));calls=[]
  current={'id':20,'tag_name':result['tag'],'published_at':'2026-11-17T12:00:00Z','draft':False,'assets':[{'name':Path(p).name,'digest':'sha256:'+hashlib.sha256(Path(p).read_bytes()).hexdigest(),'size':Path(p).stat().st_size}for p in result['assets']]}
  pages=[[current,{'id':21,'tag_name':'newer','published_at':'2026-11-17T13:00:00Z'}],[{'id':10,'tag_name':'old','published_at':'2026-11-16T12:00:00Z'},{'id':11,'tag_name':'draft-old','created_at':'2026-11-15T12:00:00Z'}]]
  def fake(*args,check=True):
   calls.append(args);value=pages if '--paginate'in args else current
   return subprocess.CompletedProcess(args,0,json.dumps(value),'')
  with patch.object(r,'gh',side_effect=fake):self.assertEqual(r.prune_older(result,'owner/repo'),['old','draft-old'])
  deletes=[c[-1]for c in calls if 'DELETE'in c];self.assertEqual(deletes,['repos/owner/repo/releases/10','repos/owner/repo/releases/11'])
  current['assets'][0]['digest']='sha256:bad';calls.clear()
  with patch.object(r,'gh',side_effect=fake),self.assertRaises(ValueError):r.prune_older(result,'owner/repo')
  self.assertFalse(any('DELETE'in c for c in calls))
  current['draft']=True;calls.clear()
  with patch.object(r,'gh',side_effect=fake),self.assertRaises(ValueError):r.prune_older(result,'owner/repo')
  self.assertFalse(any('DELETE'in c for c in calls))
if __name__=='__main__':unittest.main()
