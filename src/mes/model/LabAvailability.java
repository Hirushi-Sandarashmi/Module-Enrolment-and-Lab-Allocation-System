package mes.model;

/** Clear laboratory capacity view for tables. */
public record LabAvailability(String groupId,String timeSlot,int capacity,int occupied,int available) { }
