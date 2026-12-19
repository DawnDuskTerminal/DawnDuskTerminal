    GameTestHelper h;
    ForestRangerEntity source;
    RagdollCorpseEntity corpse;
    FakePlayer[] players;
    Vec3 previous, origin;
    double step;
    int tick, hits, streak, recovery=-1;
    boolean reset;
    java.io.PrintWriter log;
    void start(GameTestHelper helper,int speed,int round,int n){
        h=helper; step=speed/1000.; players=new FakePlayer[n];
        try {log=new java.io.PrintWriter(new java.io.FileOutputStream("s"+speed+"r"+round+"n"+n+".csv"),true);}
        catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
        log.println("tick,world,phase,cut1,cut2,dx1,dx2,hits,streak,x,y,z,net,rootStep,terrain,sleep,recovery");
        setFloor(h,1,Blocks.STONE); source=dropRanger(h,7.5,2.05,8.2,180);
        h.runAfterDelay(2,this::sample);
    }
    void sample(){
        var level=h.getLevel(); tick++;
        if(corpse==null) corpse=corpseFor(h,source);
        h.assertTrue(!corpse.isRemoved(),"尸体提前消失");
        var pos=corpse.currentPose().root(); boolean sleep=RagdollPhysicsWorld.isSleeping(corpse);
        String phase="wait"; double[] cut={Double.NaN,Double.NaN}, dx=cut.clone();
        if(reset){
            phase="reset"; reset=false;
            for(var p:players) p.setPos(p.getX()-1.2,p.getY(),p.getZ());
        }else if(previous==null && sleep && tick<289){
            phase="place";
            for(int i=0;i<players.length;i++){
                var p=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"probe"+i)); players[i]=p;
                p.setPos(pos.x-.68,h.absolutePos(new BlockPos(0,2,0)).getY(),pos.z+(i-(players.length-1)*.5)*.61);
                level.addNewPlayer(p);
            }
        }else if(previous!=null && hits<40 && tick<290){
            phase="push"; boolean valid=true;
            for(int i=0;i<players.length;i++){
                var p=players[i]; var move=new Vec3(step,0,0); double before=p.getX();
                cut[i]=step-RagdollCorpseEntity.resist(p,move).x;
                p.move(MoverType.SELF,move); dx[i]=p.getX()-before;
                valid &= cut[i]>1e-8 && dx[i]>0 && Math.abs(step-cut[i]-dx[i])<1e-7;
            }
            if(valid){if(origin==null)origin=pos; hits++; streak++;} else {reset=streak>0 && !Boolean.getBoolean("straight"); streak=0;}
        }else if(previous!=null){
            phase="recover";
            if(++recovery==0) for(var p:players) level.removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
        }
        log.println(tick+","+level.getGameTime()+","+phase+","+cut[0]+","+cut[1]+","+dx[0]+","+dx[1]+","+hits+","+streak+","+pos.x+","+pos.y+","+pos.z+","+(origin==null?0:pos.subtract(origin).horizontalDistance())+","+(previous==null?0:pos.subtract(previous).horizontalDistance())+","+RagdollPhysicsWorld.maxOverlap(corpse,false)+","+sleep+","+recovery);
        if(sleep||previous!=null)previous=pos;
        if((previous==null && tick>=289)||recovery>=200){
            log.close(); corpse.discard(); h.assertTrue(hits==40,"有效接触不足："+hits); h.assertTrue(sleep,"未恢复休眠"); h.succeed();
        }else h.runAfterDelay(1,this::sample);
    }
