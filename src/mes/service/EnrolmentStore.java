package mes.service;

import mes.model.EnrolmentRequest;
import mes.model.RequestResult;
import mes.model.SystemSnapshot;

/** Shared application contract implemented by the selected RW mechanism. */
public interface EnrolmentStore {
    void createModule(String code, int capacity, int waitingLimit);
    void createLabGroup(String moduleCode, String groupId, String timeSlot, int capacity);
    void setOpen(String moduleCode, boolean open);
    RequestResult execute(EnrolmentRequest request);
    SystemSnapshot snapshot();
    String moduleTitle(String moduleCode);
}
