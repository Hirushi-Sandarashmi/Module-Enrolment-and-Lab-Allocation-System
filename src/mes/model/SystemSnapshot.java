package mes.model;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Immutable consistent view returned to readers. */
public record SystemSnapshot(long version, Map<String, Set<String>> enrolledByModule,
                             Map<String, List<String>> waitlistByModule) {
    public SystemSnapshot {
        enrolledByModule = enrolledByModule.entrySet().stream().collect(
                java.util.stream.Collectors.toUnmodifiableMap(Map.Entry::getKey, e -> Set.copyOf(e.getValue())));
        waitlistByModule = waitlistByModule.entrySet().stream().collect(
                java.util.stream.Collectors.toUnmodifiableMap(Map.Entry::getKey, e -> List.copyOf(e.getValue())));
    }
}
