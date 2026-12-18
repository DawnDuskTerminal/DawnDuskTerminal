from pathlib import Path
import tempfile, subprocess, sys, os
base=Path(__file__).resolve().parent
root=base.parents[1]; build=root/'build'; md=build/'moddev'; dev=root/'src/ragdollDev'
argv=sys.argv[1:]
out_arg=next((a.split('=',1)[1] for a in argv if a.startswith('--out=')), None)
argv=[a for a in argv if not a.startswith('--out=')]
mode=argv[0] if argv else 'test'
assert mode in ['test','prepare','compile'], f'未知模式：{mode}'
out_root=Path(out_arg or os.environ.get('RAGDOLL_OUT') or root/'tmp/ragdoll').resolve()
out_root.mkdir(parents=True, exist_ok=True)
out=Path(tempfile.mkdtemp(prefix='live-',dir=out_root)); print(out,flush=True)
os.chdir(out); os.environ['TMPDIR']=str(out)
cache=Path.home()/'.gradle/caches/modules-2/files-2.1'
extra=[next(cache.glob(pattern)) for pattern in ['org.ode4j/core/0.5.4/*/core-0.5.4.jar','curse.maven/*/7797302/*/*7797302.jar','io.github.llamalad7/mixinextras-neoforge/0.5.3/*/*.jar']]
extra.append(md/'artifacts/neoforge-21.1.252.jar')
classes=out/'classes'; classes.mkdir()
main=build/'classes/java/main'
folders=[classes,main,build/'resources/main',dev/'resources',build/'resources/ragdollDev']
for path in folders+extra: assert path.exists(),path
cp=lambda target: list(dict.fromkeys((md/f'{target}LegacyClasspath.txt').read_text().splitlines()+list(map(str,extra))))
src=[]
mode='prepare'
corpse=root/'src/main/java/com/dawnduskterminal/modules/creature/entity/RagdollCorpseEntity.java'
probe=out/corpse.name;probe.write_text(corpse.read_text().replace('current = frame;', 'current = frame; Live.poses.println(frame.source()+","+level().getGameTime()+","+frame.encode().hashCode());'))
for name in ('Live.java','Driver.java'):
 (out/name).write_text((base/(name+'.inc')).read_text())
src.extend([out/'Live.java',out/'Driver.java'])
subprocess.run(['javac','-J-XX:-UsePerfData',f'-J-Djava.io.tmpdir={out}','-proc:none','-cp',':'.join(cp('gameTestServer')+[str(main)]),'-d',classes,*src,probe],check=True,stderr=(out/'compile.log').open('w'))
if mode=='compile': sys.exit()
for name in (['gameTestServer'] if mode=='test' else ['server','client1','client2']):
 target='client' if name.startswith('client') else name
 d=out/name; d.mkdir(); legacy=d/'legacy.txt'; legacy.write_text('\n'.join([p for p in cp(target) if p!=str(extra[1])])+'\n')
 (d/"config").mkdir(); (d/"config/fml.toml").write_text("versionCheck = false\n")
 (d/"mods").mkdir(); (d/"mods"/extra[1].name).symlink_to(extra[1])
 args=(md/f'{target}RunVmArgs.txt').read_text().replace(str(md/f'{target}LegacyClasspath.txt'),str(legacy))
 args+='\n-XX:-UsePerfData\n-Djava.io.tmpdir='+str(d)+'\n-Dddt.ragdoll.serverDefault=true\n-Dfml.modFolders='+':'.join('dawnduskterminal%%'+str(f) for f in folders)+'\n'
 args+='-Dneoforge.enabledGameTestNamespaces=dawnduskterminalragdoll\n-cp\n'+':'.join([p for p in cp(target) if p!=str(extra[1])])+'\n'
 args+=(md/f'{target}RunProgramArgs.txt').read_text()+'\n'
 if target=='client': args+='--username\nRagdollTester'+name[-1]+'\n'
 (d/'launch.args').write_text(args)
 if mode=='test': sys.exit(subprocess.run(['java','-Dstraight='+os.getenv('STRAIGHT','false'),'@launch.args'],cwd=d,stdout=(d/'console.log').open('w'),stderr=subprocess.STDOUT).returncode)
 if target=='client':
  (d/'options.txt').write_text('version:3955\nrenderDistance:2\nsimulationDistance:5\nenableVsync:false\nmaxFps:35\ngraphicsMode:0\nparticles:2\nrenderClouds:"false"\nforceUnicodeFont:false\nlang:en_us\nlastServer:\nskipMultiplayerWarning:true\nonboardAccessibility:false\npauseOnLostFocus:false\n')
  with (d/'launch.args').open('a') as f:f.write('--quickPlayMultiplayer\n127.0.0.1:25586\n--width\n480\n--height\n320\n')
 else:
  (d/'server.properties').write_text('server-ip=127.0.0.1\nserver-port=25586\nonline-mode=false\nenforce-secure-profile=false\nview-distance=3\nsimulation-distance=3\nallow-flight=true\nlevel-type=minecraft:flat\ngenerate-structures=false\nspawn-animals=true\nspawn-monsters=false\nspawn-protection=0\ndifficulty=normal\n')
