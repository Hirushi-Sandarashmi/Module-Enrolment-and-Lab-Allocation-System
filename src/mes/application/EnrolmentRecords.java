package mes.application;

import mes.model.EnrolmentRequest;
import mes.model.RequestResult;
import mes.model.SystemSnapshot;

/** Application boundary for domain transactions and consistent reads. */
public interface EnrolmentRecords {
    RequestResult execute(EnrolmentRequest request);
    SystemSnapshot snapshot();
    String moduleTitle(String moduleCode);
}
