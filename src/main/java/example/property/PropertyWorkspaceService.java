package example.property;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PropertyWorkspaceService {
    private final InfraiPropertyClient client;
    private final String proofName;

    public PropertyWorkspaceService(InfraiPropertyClient client, @Value("${property.proof-name}") String proofName) {
        this.client = client;
        this.proofName = proofName;
    }

    public record MaintenanceRequest(String unit, String summary) {}
    public record TenantDocument(String unit, String title) {}
    public record InspectionReminder(String unit, String dueDate) {}
    public record Enrollment(String domain, String email, String name, String proofToken,
                             List<MaintenanceRequest> maintenanceRequests,
                             List<TenantDocument> tenantDocuments,
                             List<InspectionReminder> inspectionReminders) {}
    public record WorkspaceJoin(String workspace, String email, String state) {}

    public WorkspaceJoin enroll(Enrollment input) {
        if (input.domain() == null || input.domain().isBlank() || input.email() == null
                || !input.email().toLowerCase(java.util.Locale.ROOT).endsWith("@" + input.domain().toLowerCase(java.util.Locale.ROOT))
                || input.proofToken() == null || input.proofToken().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Company domain, matching employee email and TXT proof are required");
        }
        String zoneId = client.addDomain(input.domain()).path("zone_id").asText();
        if (zoneId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Domain response has no zone_id");
        }
        client.createTxt(zoneId, proofName, input.proofToken());
        JsonNode verification = client.verifyDomain(input.domain());
        if (!verification.path("verified").asBoolean(false)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Domain ownership is pending verification");
        }
        Map<String, Object> workspace = Map.of(
                "domain", input.domain(),
                "maintenanceRequests", input.maintenanceRequests() == null ? List.of() : input.maintenanceRequests(),
                "tenantDocuments", input.tenantDocuments() == null ? List.of() : input.tenantDocuments(),
                "inspectionReminders", input.inspectionReminders() == null ? List.of() : input.inspectionReminders());
        client.createUser(input.email(), input.name(), workspace);
        return new WorkspaceJoin(input.domain(), input.email(), "joined");
    }
}
