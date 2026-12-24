package mes.benchmark;

import mes.configuration.StrategyFactory;
import mes.model.*;
import mes.readerswriters.StateAccess;
import mes.service.ConcurrentEnrolmentRecords;
import java.io.BufferedWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.LongAdder;
import java.util.concurrent.atomic.AtomicLong;

/** Runs a warmed 9 x 3 x 2 x 3 benchmark matrix and writes reproducible CSV rows. */
public final class BenchmarkRunner {
    private static final int OPS=10_000;
    private static final int WARMUP_OPS=2_000;

    public static void main(String[] args) throws Exception {
        Path out=Path.of(args.length==0?"benchmark-results.csv":args[0]);
        try(BufferedWriter writer=Files.newBufferedWriter(out)) {
            writer.write("pc,rw,workload,contention,repetition,read_expected,write_expected,read_completed,write_completed,elapsed_ms,throughput_ops_s,read_median_latency_us,read_p95_latency_us,write_median_latency_us,write_p95_latency_us,producer_submit_avg_us,consumer_wait_avg_us,failures");
            writer.newLine();
            for(String pc:List.of("PC1","PC2","PC3")) for(String rw:List.of("RW1","RW2","RW3"))
                for(int workload=0;workload<3;workload++) for(int contention=0;contention<2;contention++) {
                    run(pc,rw,workload,contention,0,WARMUP_OPS);
                    System.out.printf("Warm-up complete: %s + %s, workload %d, contention %d%n",pc,rw,workload,contention);
                    for(int repetition=1;repetition<=3;repetition++) {
                        String row=run(pc,rw,workload,contention,repetition,OPS);
                        writer.write(row);writer.newLine();writer.flush();System.out.println(row);
                    }
                }
        }
        System.out.println("Benchmark complete. Saved 162 measured runs to "+out.toAbsolutePath());
    }

    private static String run(String pc,String rw,int workload,int contention,int repetition,int operations) throws Exception {
        int producers=contention==0?2:10, consumers=contention==0?2:10, readers=contention==0?4:20;
        int writes=(int)(operations*(workload==0?.10:workload==1?.50:.90));
        int reads=operations-writes;
        var queue=StrategyFactory.<EnrolmentRequest>queue(pc,100);
        StateAccess access=StrategyFactory.records(rw,true);
        var store=new ConcurrentEnrolmentRecords(access);
        store.createModule("M",operations,operations);
        store.createLabGroup("M","L","T",operations);
        store.setOpen("M",true);

        List<Long> readLatency=Collections.synchronizedList(new ArrayList<>());
        List<Long> writeLatency=Collections.synchronizedList(new ArrayList<>());
        LongAdder producerSubmitNanos=new LongAdder(),consumerWaitNanos=new LongAdder(),failures=new LongAdder();
        AtomicLong readCompleted=new AtomicLong(),writeCompleted=new AtomicLong();
        CountDownLatch start=new CountDownLatch(1);

        Thread[] consumerThreads=new Thread[consumers];
        for(int c=0;c<consumers;c++) consumerThreads[c]=new Thread(()->{
            try {
                start.await();
                while(true) {
                    long waitStart=System.nanoTime();
                    EnrolmentRequest request=queue.take();
                    consumerWaitNanos.add(System.nanoTime()-waitStart);
                    if(request==null)return;
                    long operationStart=System.nanoTime();
                    RequestResult result=store.execute(request);
                    writeLatency.add(TimeUnit.NANOSECONDS.toMicros(System.nanoTime()-operationStart));
                    writeCompleted.incrementAndGet();
                    if(!result.successful())failures.increment();
                }
            } catch(InterruptedException e){Thread.currentThread().interrupt();failures.increment();} catch(RuntimeException e){failures.increment();}
        },"consumer-"+c);

        Thread[] readerThreads=new Thread[readers];
        for(int r=0;r<readers;r++){final int part=r;readerThreads[r]=new Thread(()->{
            try{start.await();for(int n=part;n<reads;n+=readers){long operationStart=System.nanoTime();store.snapshot();readLatency.add(TimeUnit.NANOSECONDS.toMicros(System.nanoTime()-operationStart));readCompleted.incrementAndGet();}}
            catch(InterruptedException e){Thread.currentThread().interrupt();failures.increment();}
        },"reader-"+r);}

        Thread[] producerThreads=new Thread[producers];
        for(int p=0;p<producers;p++){final int part=p;producerThreads[p]=new Thread(()->{
            try{start.await();for(int i=part;i<writes;i+=producers){long submitStart=System.nanoTime();queue.submit(new EnrolmentRequest(i,RequestType.ENROL,"S"+i,"M","L"));producerSubmitNanos.add(System.nanoTime()-submitStart);}}
            catch(InterruptedException e){Thread.currentThread().interrupt();failures.increment();}
        },"producer-"+p);}

        for(Thread t:consumerThreads)t.start();for(Thread t:readerThreads)t.start();for(Thread t:producerThreads)t.start();
        long begin=System.nanoTime();start.countDown();
        for(Thread t:producerThreads)t.join();
        queue.close();
        for(Thread t:consumerThreads)t.join(60_000);
        for(Thread t:readerThreads)t.join(60_000);
        long elapsed=System.nanoTime()-begin;
        for(Thread t:consumerThreads)if(t.isAlive()){t.interrupt();failures.increment();}
        for(Thread t:readerThreads)if(t.isAlive()){t.interrupt();failures.increment();}

        long elapsedMs=TimeUnit.NANOSECONDS.toMillis(elapsed);
        double throughput=elapsed==0?0:(readCompleted.get()+writeCompleted.get())/(elapsed/1_000_000_000.0);
        double producerAvg=writeCompleted.get()==0?0:producerSubmitNanos.sum()/Math.max(1,writes)/1000.0;
        double consumerAvg=writeCompleted.get()==0?0:consumerWaitNanos.sum()/Math.max(1,writeCompleted.get()+consumers)/1000.0;
        if(repetition==0){if(failures.sum()>0||readCompleted.get()!=reads||writeCompleted.get()!=writes)throw new IllegalStateException("JVM warm-up did not complete cleanly for "+pc+" + "+rw);return "";}
        return String.format(Locale.ROOT,"%s,%s,%d,%d,%d,%d,%d,%d,%d,%d,%.2f,%d,%d,%d,%d,%.2f,%.2f,%d",
                pc,rw,workload,contention,repetition,reads,writes,readCompleted.get(),writeCompleted.get(),elapsedMs,throughput,
                percentile(readLatency,.50),percentile(readLatency,.95),percentile(writeLatency,.50),percentile(writeLatency,.95),
                producerAvg,consumerAvg,failures.sum());
    }

    private static long percentile(List<Long> values,double percentile){
        if(values.isEmpty())return 0;
        long[] sorted; synchronized(values){sorted=values.stream().mapToLong(Long::longValue).sorted().toArray();}
        int index=(int)Math.ceil(sorted.length*percentile)-1;
        return sorted[Math.max(0,Math.min(index,sorted.length-1))];
    }
}