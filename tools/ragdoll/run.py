from pathlib import Path
from game_test import dependencies, launch_test, parse_test_engine, program_args, vm_args
import tempfile, subprocess, sys, os
base=Path(__file__).resolve().parent
root=base.parents[1]; build=root/'build'; md=build/'moddev'; dev=root/'src/ragdollDev'
argv=sys.argv[1:]
out_arg=next((a.split('=',1)[1] for a in argv if a.startswith('--out=')), None)
argv=[a for a in argv if not a.startswith('--out=')]
engine=parse_test_engine(argv,'run.py')
mode=argv[0]
if not engine and argv not in (['prepare'],['compile']): raise SystemExit('仅 test 模式接受引擎参数。')
out_root=Path(out_arg or os.environ.get('RAGDOLL_OUT') or root/'tmp/ragdoll').resolve()
out_root.mkdir(parents=True, exist_ok=True)
out=Path(tempfile.mkdtemp(prefix='stack-',dir=out_root)); print(out,flush=True)
os.chdir(out); os.environ['TMPDIR']=str(out)
_,twilight,extra=dependencies(md)
classes=out/'classes'; classes.mkdir()
main=build/'classes/java/main'
folders=[main,build/'resources/main',classes,dev/'resources',build/'resources/ragdollDev']
for path in folders+extra: assert path.exists(),path
cp=lambda target: list(dict.fromkeys((md/f'{target}LegacyClasspath.txt').read_text().splitlines()+list(map(str,extra))))
# 以堆叠探针替换游侠用例；专用套件的 JoltSkeletonTests 依赖被替换的原夹具。
tests=dev/'java/com/dawnduskterminal/gametest/RangerCorpseTests.java'
src=[f for f in (dev/'java').rglob('*.java') if f not in (tests,tests.with_name('JoltSkeletonTests.java'))]
t=tests.read_text(); methods=''
for speed in [20,35,50]:
 for r in range(1,4):
  for n in [1,2]:
   methods+=f'''@GameTest(template="ddt_empty", batch="stack{r}", timeoutTicks=510)
   public static void stack{speed}r{r}n{n}(GameTestHelper h) {{new StackProbe().start(h,{speed},{r},{n});}}\n'''
probe=out/'StackProbe.java'; probe.write_text(t[:t.index('public final class')]+ 'public final class StackProbe {\n'+methods+(base/'probe.java.inc').read_text()+t[t.index('    private static void setFloor'):])
subprocess.run(['javac','-J-XX:-UsePerfData',f'-J-Djava.io.tmpdir={out}','-proc:none','-cp',':'.join(cp('gameTestServer')+[str(main)]),'-d',classes,*src,probe],check=True,stderr=(out/'compile.log').open('w'))
if mode=='compile': sys.exit()
for name in (['gameTestServer'] if mode=='test' else ['server','client1','client2']):
 target='client' if name.startswith('client') else name
 runtime=[p for p in cp(target) if p!=str(twilight)]
 d=out/name; d.mkdir(); legacy=d/'legacy.txt'; legacy.write_text('\n'.join(runtime)+'\n')
 (d/"config").mkdir(); (d/"config/fml.toml").write_text("versionCheck = false\n")
 (d/"mods").mkdir(); (d/"mods"/twilight.name).symlink_to(twilight)
 args=vm_args(md,target,legacy,engine)
 args+='\n-XX:-UsePerfData\n-Djava.io.tmpdir='+str(d)+'\n'
 if '-Dddt.ragdoll.serverDefault=true' not in args: args+='-Dddt.ragdoll.serverDefault=true\n'
 args+='-Dfml.modFolders='+':'.join('dawnduskterminal%%'+str(f) for f in folders)+'\n'
 args+='-cp\n'+':'.join(runtime)+'\n'
 args+=program_args(md,target,name)
 (d/'launch.args').write_text(args)
 if mode=='test': launch_test(d,engine,37)
