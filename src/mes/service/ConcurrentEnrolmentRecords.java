package mes.service;

import mes.model.EnrolmentRequest;
import mes.model.RequestResult;
import mes.model.SystemSnapshot;
import mes.model.LabAvailability;
import mes.model.RequestType;
import mes.readerswriters.StateAccess;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/** One domain implementation shared by RW1/RW2/RW3; all mutations commit under selected writer access. */
public final class ConcurrentEnrolmentRecords implements EnrolmentStore, mes.application.EnrolmentRecords {
    private static final class ModuleState {
        int capacity, waitingLimit; boolean open; String title=""; int year;
        final LinkedHashMap<String, String> enrolled = new LinkedHashMap<>();
        final ArrayDeque<Waiting> waiting = new ArrayDeque<>();
        final LinkedHashMap<String, Lab> labs = new LinkedHashMap<>();
        ModuleState(int c, int w) { capacity=c; waitingLimit=w; }
    }
    private record Lab(String timeSlot, int capacity) { }
    private record Waiting(String student, String preferredLab) { }
    private final StateAccess access;
    private final Map<String, ModuleState> modules = new TreeMap<>();
    private final CopyOnWriteArrayList<SystemSnapshot> published = new CopyOnWriteArrayList<>();
    private long version;
    public ConcurrentEnrolmentRecords(StateAccess access) {
        this.access=Objects.requireNonNull(access);
        published.add(new SystemSnapshot(0, Map.of(), Map.of()));
    }
    public void createModule(String code,int capacity,int waitingLimit) { createModule(code,0,"",capacity,waitingLimit); }
    public void createModule(String code,int year,String title,int capacity,int waitingLimit) {
        if(capacity<1||waitingLimit<0) throw new IllegalArgumentException("invalid capacities");
        write(() -> { ModuleState m=new ModuleState(capacity,waitingLimit); m.year=year; m.title=Objects.requireNonNull(title); if(modules.putIfAbsent(code,m)!=null) throw new IllegalArgumentException("module exists: "+code); publish(); });
    }
    public void createLabGroup(String moduleCode,String groupId,String timeSlot,int capacity) {
        if(capacity<1) throw new IllegalArgumentException("lab capacity must be positive");
        write(() -> { ModuleState m=require(moduleCode); if(m.labs.putIfAbsent(groupId,new Lab(timeSlot,capacity))!=null) throw new IllegalArgumentException("lab exists"); publish(); });
    }
    public void setOpen(String moduleCode,boolean open) { write(() -> { require(moduleCode).open=open; publish(); }); }
    public RequestResult execute(EnrolmentRequest r) {
        if(r.type()==RequestType.STOP) return RequestResult.accepted(r.requestId(),"stop signal");
        final RequestResult[] result=new RequestResult[1];
        write(() -> { ModuleState m=require(r.moduleCode()); result[0]=switch(r.type()) {
            case ENROL -> enrol(m,r);
            case WITHDRAW -> withdraw(m,r);
            case INCREASE_CAPACITY -> {m.capacity+=r.capacityDelta(); promote(m); yield RequestResult.accepted(r.requestId(),"capacity increased; promotion checked");}
            case INCREASE_LAB_CAPACITY -> {
                Lab lab=m.labs.get(r.preferredLabGroup());
                if(lab==null) yield RequestResult.rejected(r.requestId(),"laboratory group not found");
                if(r.capacityDelta()>Integer.MAX_VALUE-lab.capacity) yield RequestResult.rejected(r.requestId(),"laboratory capacity is too large");
                m.labs.put(r.preferredLabGroup(),new Lab(lab.timeSlot,lab.capacity+r.capacityDelta()));
                promote(m);
                yield RequestResult.accepted(r.requestId(),"lab capacity increased; promotion checked");
            }
            case STOP -> throw new IllegalStateException();
        }; if(result[0].successful()) publish(); });
        return result[0];
    }
    private RequestResult enrol(ModuleState m,EnrolmentRequest r) {
        if(!m.open) return RequestResult.rejected(r.requestId(),"enrolment is closed");
        if(m.enrolled.containsKey(r.studentId())||m.waiting.stream().anyMatch(w->w.student.equals(r.studentId()))) return RequestResult.rejected(r.requestId(),"duplicate enrolment/request");
        String lab=availableLab(m,r.preferredLabGroup());
        if(m.waiting.isEmpty() && m.enrolled.size()<m.capacity && lab!=null) {m.enrolled.put(r.studentId(),lab); return RequestResult.accepted(r.requestId(),"enrolled in "+lab);}
        if(m.enrolled.size()<m.capacity && lab==null) return RequestResult.rejected(r.requestId(),"selected lab is full or unavailable; no partial allocation");
        if(m.waiting.size()<m.waitingLimit) {m.waiting.addLast(new Waiting(r.studentId(),r.preferredLabGroup())); return RequestResult.accepted(r.requestId(),"added to FIFO waitlist");}
        return RequestResult.rejected(r.requestId(),"no compatible place and waitlist full");
    }
    private RequestResult withdraw(ModuleState m,EnrolmentRequest r) {
        if(m.enrolled.remove(r.studentId())!=null) {promote(m); return RequestResult.accepted(r.requestId(),"withdrawn; waitlist promotion checked");}
        boolean removed=m.waiting.removeIf(w->w.student.equals(r.studentId()));
        return removed?RequestResult.accepted(r.requestId(),"removed from waitlist"):RequestResult.rejected(r.requestId(),"student not found");
    }
    private void promote(ModuleState m) {
        while(!m.waiting.isEmpty() && m.enrolled.size()<m.capacity) {
            Waiting head=m.waiting.peekFirst(); String lab=availableLab(m,head.preferredLab);
            if(lab==null) break;
            m.waiting.removeFirst(); m.enrolled.put(head.student,lab);
        }
    }
    private String availableLab(ModuleState m,String preferred) {
        if(preferred!=null && !preferred.equalsIgnoreCase("ANY") && !preferred.equalsIgnoreCase("AUTO")) { Lab l=m.labs.get(preferred); return l!=null && used(m,preferred)<l.capacity?preferred:null; }
        return m.labs.entrySet().stream().filter(e->used(m,e.getKey())<e.getValue().capacity).map(Map.Entry::getKey).findFirst().orElse(null);
    }
    private int used(ModuleState m,String id) { return (int)m.enrolled.values().stream().filter(id::equals).count(); }
    private ModuleState require(String code) { ModuleState m=modules.get(code); if(m==null) throw new IllegalArgumentException("unknown module "+code); return m; }
    public String moduleTitle(String code){access.lockRead();try{return require(code).title;}finally{access.unlockRead();}}
    /** Browse available module codes. */
    public List<String> browseModules() {
        access.lockRead(); try { return List.copyOf(modules.keySet()); } finally { access.unlockRead(); }
    }
    /** Read one module's capacity and current allocation. */
    public String moduleAvailability(String code) {
        access.lockRead(); try { ModuleState m=require(code); return (m.year>0?"("+m.year+") ":"")+code+(m.title.isBlank()?"":" "+m.title)+" seats="+m.enrolled.size()+"/"+m.capacity+" open="+m.open; } finally { access.unlockRead(); }
    }
    public int waitlistLimit(String code){access.lockRead();try{return require(code).waitingLimit;}finally{access.unlockRead();}}
    public List<LabAvailability> labDetails(String code) {
        access.lockRead(); try { ModuleState m=require(code); List<LabAvailability> out=new ArrayList<>(); m.labs.forEach((id,lab)->{int n=used(m,id);out.add(new LabAvailability(id,lab.timeSlot,lab.capacity,n,lab.capacity-n));});return List.copyOf(out); } finally { access.unlockRead(); }
    }    /** Read lab-group capacities for a module. */
    public Map<String,String> labAvailability(String code) {
        access.lockRead(); try { ModuleState m=require(code); Map<String,String> result=new TreeMap<>(); m.labs.forEach((id,lab)->result.put(id,"places="+used(m,id)+"/"+lab.capacity+" slot="+lab.timeSlot)); return Map.copyOf(result); } finally { access.unlockRead(); }
    }
    /** Return this student's current enrolled modules and allocated labs. */
    public Map<String,String> enrolledModulesForStudent(String studentId) {
        access.lockRead(); try { Map<String,String> result=new TreeMap<>(); modules.forEach((code,m)->{String lab=m.enrolled.get(studentId);if(lab!=null)result.put(code,lab);});return Map.copyOf(result); } finally { access.unlockRead(); }
    }    /** Tell a student whether they are enrolled, waitlisted, or absent. */
    public String studentStatus(String code,String studentId) {
        access.lockRead(); try { ModuleState m=require(code); String lab=m.enrolled.get(studentId); if(lab!=null)return "ENROLLED in "+lab; int pos=1; for(Waiting w:m.waiting){if(w.student.equals(studentId))return "WAITLIST position "+pos;pos++;} return "NOT FOUND"; } finally { access.unlockRead(); }
    }
    public void increaseCapacity(String code,int delta) {
        if(delta<1)throw new IllegalArgumentException("increase must be positive");
        write(()->{ModuleState m=require(code);m.capacity+=delta;promote(m);publish();});
    }    public SystemSnapshot snapshot() {
        if(access.strategyName().startsWith("RW3")) return published.get(0);
        access.lockRead(); try { return makeSnapshot(); } finally { access.unlockRead(); }
    }
    private void publish() { version++; SystemSnapshot s=makeSnapshot(); if(published.isEmpty()) published.add(s); else published.set(0,s); }
    private SystemSnapshot makeSnapshot() {
        Map<String,Set<String>> e=new TreeMap<>(); Map<String,List<String>> w=new TreeMap<>();
        modules.forEach((c,m)->{e.put(c,new LinkedHashSet<>(m.enrolled.keySet())); w.put(c,m.waiting.stream().map(Waiting::student).toList());});
        return new SystemSnapshot(version,e,w);
    }
    private void write(Runnable r) { access.lockWrite(); try {r.run();} finally {access.unlockWrite();} }
}
