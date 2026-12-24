package mes.benchmark;

import mes.configuration.StrategyFactory;
import mes.model.*;
import mes.readerswriters.StateAccess;
import mes.service.ConcurrentEnrolmentRecords;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.LongAdder;

/** Runs the required 9 x 3 x 2 x 3 matrix and writes measured CSV data. */
public final class BenchmarkRunner {
    private static final int OPS=10_000;
    public static void main(String[] args) throws Exception {
        Path out=Path.of(args.length==0?"benchmark-results.csv":args[0]);
        try(BufferedWriter w=Files.newBufferedWriter(out)) {
            w.write("pc,rw,workload,contention,repetition,completed,elapsed_ms,throughput_ops_s,median_latency_us,p95_latency_us,failures"); w.newLine();
            for(String pc:List.of("PC1","PC2","PC3")) for(String rw:List.of("RW1","RW2","RW3"))
                for(int workload=0;workload<3;workload++) for(int level=0;level<2;level++) for(int rep=1;rep<=3;rep++) {
                    String row=run(pc,rw,workload,level,rep); w.write(row); w.newLine(); w.flush(); System.out.println(row);
                }
        }
    }
    private static String run(String pc,String rw,int workload,int level,int rep) throws Exception {
        int producers=level==0?2:10, consumers=level==0?2:10, readers=level==0?4:20;
        int writes=(int)(OPS*(workload==0?.10:workload==1?.50:.90)); int reads=OPS-writes;
        var queue=StrategyFactory.<EnrolmentRequest>queue(pc,100); StateAccess access=StrategyFactory.records(rw,true);
        var store=new ConcurrentEnrolmentRecords(access); store.createModule("M",OPS,OPS); store.createLabGroup("M","L","T",OPS); store.setOpen("M",true);
        List<Long> latency=Collections.synchronizedList(new ArrayList<>()); LongAdder failures=new LongAdder();
        Thread[] cs=new Thread[consumers]; for(int c=0;c<consumers;c++) cs[c]=new Thread(()->{try{while(true){var r=queue.take();if(r==null)return;long st=System.nanoTime();var result=store.execute(r);latency.add((System.nanoTime()-st)/1000);if(!result.successful())failures.increment();}}catch(InterruptedException e){Thread.currentThread().interrupt();failures.increment();}},"consumer-"+c);
        Thread[] rs=new Thread[readers]; for(int i=0;i<readers;i++){final int part=i; rs[i]=new Thread(()->{for(int n=part;n<reads;n+=readers){long st=System.nanoTime();store.snapshot();latency.add((System.nanoTime()-st)/1000);}},"reader-"+i);}
        Thread[] ps=new Thread[producers]; CountDownLatch start=new CountDownLatch(1);
        for(int p=0;p<producers;p++){final int part=p;ps[p]=new Thread(()->{try{start.await();for(int i=part;i<writes;i+=producers)queue.submit(new EnrolmentRequest(i,RequestType.ENROL,"S"+i,"M","L"));}catch(Exception e){failures.increment();Thread.currentThread().interrupt();}},"producer-"+p);}
        for(Thread t:cs)t.start();for(Thread t:rs)t.start();for(Thread t:ps)t.start();
        long begin=System.nanoTime();start.countDown();for(Thread t:ps)t.join();queue.close();for(Thread t:cs)t.join(60_000);for(Thread t:rs)t.join();long elapsed=System.nanoTime()-begin;
        for(Thread t:cs)if(t.isAlive()){t.interrupt();failures.increment();}
        long[] x=latency.stream().mapToLong(Long::longValue).sorted().toArray();long med=x.length==0?0:x[(x.length-1)/2];long p95=x.length==0?0:x[(int)Math.ceil(x.length*.95)-1];
        long ms=TimeUnit.NANOSECONDS.toMillis(elapsed);double throughput=(writes+reads)/(elapsed/1e9);
        return String.format(Locale.ROOT,"%s,%s,%d,%d,%d,%d,%d,%.2f,%d,%d,%d",pc,rw,workload,level,rep,(writes+reads),ms,throughput,med,p95,failures.sum());
    }
}
