package mes.testing;

import mes.configuration.StrategyFactory;
import mes.model.*;
import mes.readerswriters.StateAccess;
import mes.service.ConcurrentEnrolmentRecords;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Ten assignment scenarios exercised with each of the nine PC/RW pairings. */
public final class CorrectnessSuite {
    private static int checks;
    public static void main(String[] args) throws Exception {
        for (String pc : List.of("PC1","PC2","PC3")) for (String rw : List.of("RW1","RW2","RW3")) {
            t1LastPlace(pc,rw); t2SelectedLabFull(pc,rw); t3WaitlistBounded(pc,rw);
            t4Promotion(pc,rw); t4LabCapacityPromotion(pc,rw); t5BlockedHead(pc,rw); t6ConsistentSnapshots(pc,rw);
            t7FullQueueBlocks(pc); t8EmptyQueueWaits(pc); t9Contention(pc,rw); t10InterruptAndShutdown(pc);
        }
        System.out.println("PASS: " + checks + " assertions; all 10 scenarios run for all 9 configurations");
    }
    private static ConcurrentEnrolmentRecords store(String rw,int moduleCap,int labCap,int waitCap) {
        StateAccess access=StrategyFactory.records(rw,true); var s=new ConcurrentEnrolmentRecords(access);
        s.createModule("M",moduleCap,waitCap); s.createLabGroup("M","Lab-1","MON",labCap); s.createLabGroup("M","Lab-2","TUE",labCap); s.setOpen("M",true); return s;
    }
    private static EnrolmentRequest req(long id,String student,String lab){return new EnrolmentRequest(id,RequestType.ENROL,student,"M",lab);}
    private static void t1LastPlace(String pc,String rw)throws Exception {
        var s=store(rw,1,1,10); int n=12; var gate=new CountDownLatch(1); var done=new CountDownLatch(n); var wins=new AtomicInteger();
        for(int i=0;i<n;i++){final int k=i;new Thread(()->{try{gate.await();if(s.execute(req(k,"S"+k,"Lab-1")).message().startsWith("enrolled"))wins.incrementAndGet();}catch(Exception e){throw new RuntimeException(e);}finally{done.countDown();}}).start();}
        gate.countDown(); check(done.await(5,TimeUnit.SECONDS)&&wins.get()==1&&s.snapshot().enrolledByModule().get("M").size()==1,pc+rw+" T1");
    }
    private static void t2SelectedLabFull(String pc,String rw){var s=store(rw,2,1,5);s.execute(req(1,"A","Lab-1"));check(!s.execute(req(2,"B","Lab-1")).successful()&&s.snapshot().enrolledByModule().get("M").size()==1,pc+rw+" T2");check(s.execute(req(3,"C","AUTO")).successful()&&s.snapshot().enrolledByModule().get("M").contains("C"),pc+rw+" automatic compatible lab assignment");}
    private static void t3WaitlistBounded(String pc,String rw){var s=store(rw,1,1,2);s.execute(req(1,"A","Lab-1"));s.execute(req(2,"B","Lab-1"));s.execute(req(3,"C","Lab-1"));check(s.execute(req(4,"D","Lab-1")).successful()==false&&s.snapshot().waitlistByModule().get("M").size()==2,pc+rw+" T3");}
    private static void t4Promotion(String pc,String rw){var s=store(rw,1,1,3);s.execute(req(1,"A","Lab-1"));s.execute(req(2,"B","Lab-1"));s.execute(new EnrolmentRequest(3,RequestType.WITHDRAW,"A","M",null));check(s.snapshot().enrolledByModule().get("M").contains("B")&&s.snapshot().waitlistByModule().get("M").isEmpty(),pc+rw+" T4");}
    private static void t4LabCapacityPromotion(String pc,String rw){var s=store(rw,1,1,3);s.execute(req(1,"A","Lab-1"));s.execute(req(2,"B","Lab-1"));s.execute(new EnrolmentRequest(3,RequestType.INCREASE_CAPACITY,null,"M",null,1));check(s.snapshot().waitlistByModule().get("M").equals(List.of("B")),pc+rw+" waitlist remains while lab is full");var result=s.execute(new EnrolmentRequest(4,RequestType.INCREASE_LAB_CAPACITY,null,"M","Lab-1",1));var lab=s.labDetails("M").stream().filter(x->x.groupId().equals("Lab-1")).findFirst().orElseThrow();check(result.successful()&&lab.capacity()==2&&s.snapshot().enrolledByModule().get("M").contains("B")&&s.snapshot().waitlistByModule().get("M").isEmpty(),pc+rw+" lab capacity request promotes FIFO head");}
    private static void t5BlockedHead(String pc,String rw){var s=store(rw,1,1,4);s.execute(req(1,"A","Lab-1"));s.execute(req(2,"B","Lab-1"));s.execute(req(3,"C","Lab-2"));s.execute(new EnrolmentRequest(4,RequestType.INCREASE_CAPACITY,null,"M",null,1));check(s.snapshot().waitlistByModule().get("M").equals(List.of("B","C"))&&!s.snapshot().enrolledByModule().get("M").contains("C"),pc+rw+" T5");}
    private static void t6ConsistentSnapshots(String pc,String rw)throws Exception{var s=store(rw,5,5,5);var pool=Executors.newFixedThreadPool(6);for(int i=0;i<5;i++){final int k=i;pool.submit(()->s.execute(req(k,"S"+k,"Lab-1")));}var f=pool.submit(()->{for(int i=0;i<200;i++){var x=s.snapshot();if(x.enrolledByModule().get("M").size()>5)throw new AssertionError("capacity invariant");}});f.get(5,TimeUnit.SECONDS);pool.shutdown();check(pool.awaitTermination(5,TimeUnit.SECONDS),pc+rw+" T6");}
    private static void t7FullQueueBlocks(String pc)throws Exception{var q=StrategyFactory.<EnrolmentRequest>queue(pc,1);q.submit(req(1,"A","Lab-1"));var done=new CountDownLatch(1);Thread p=new Thread(()->{try{q.submit(req(2,"B","Lab-1"));done.countDown();}catch(Exception ignored){}});p.start();Thread.sleep(60);boolean blocked=done.getCount()==1;q.take();check(blocked&&done.await(2,TimeUnit.SECONDS),pc+" T7");q.close();p.join();}
    private static void t8EmptyQueueWaits(String pc)throws Exception{var q=StrategyFactory.<EnrolmentRequest>queue(pc,1);var done=new CountDownLatch(1);Thread c=new Thread(()->{try{q.take();done.countDown();}catch(Exception ignored){}});c.start();Thread.sleep(60);boolean waiting=done.getCount()==1;q.submit(req(1,"A","Lab-1"));check(waiting&&done.await(2,TimeUnit.SECONDS),pc+" T8");q.close();c.join();}
    private static void t9Contention(String pc,String rw)throws Exception{var s=store(rw,30,30,30);int n=20;var pool=Executors.newFixedThreadPool(8);for(int i=0;i<n;i++){final int k=i;pool.submit(()->s.execute(req(k,"S"+k,"Lab-1")));pool.submit(s::snapshot);}pool.shutdown();check(pool.awaitTermination(5,TimeUnit.SECONDS)&&s.snapshot().enrolledByModule().get("M").size()<=30,pc+rw+" T9");}
    private static void t10InterruptAndShutdown(String pc)throws Exception{var q=StrategyFactory.<EnrolmentRequest>queue(pc,1);var stopped=new CountDownLatch(1);Thread t=new Thread(()->{try{q.take();}catch(InterruptedException e){stopped.countDown();Thread.currentThread().interrupt();}});t.start();Thread.sleep(40);t.interrupt();check(stopped.await(2,TimeUnit.SECONDS),pc+" T10 interrupt");q.close();t.join();check(q.take()==null,pc+" T10 close");}
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
}
