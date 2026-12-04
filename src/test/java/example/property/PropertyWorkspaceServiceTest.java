package example.property;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class PropertyWorkspaceServiceTest {
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void unverifiedDomainDoesNotJoinEmployee() throws Exception {
        InfraiPropertyClient client = mock(InfraiPropertyClient.class);
        when(client.addDomain("oakproperty.example")).thenReturn(json.readTree("{\"zone_id\":\"zone-4\"}"));
        when(client.verifyDomain("oakproperty.example")).thenReturn(json.readTree("{\"verified\":false}"));
        PropertyWorkspaceService service = new PropertyWorkspaceService(client, "_property-workspace");
        var input = new PropertyWorkspaceService.Enrollment("oakproperty.example", "lea@oakproperty.example",
                "Lea", "proof-123", List.of(new PropertyWorkspaceService.MaintenanceRequest("4B", "Leaking tap")),
                List.of(), List.of());

        ResponseStatusException rejection = assertThrows(ResponseStatusException.class, () -> service.enroll(input));

        assertEquals(409, rejection.getStatusCode().value());
        verify(client).createTxt("zone-4", "_property-workspace", "proof-123");
        verify(client, never()).createUser(anyString(), any(), anyMap());
    }

    @Test
    void verifiedDomainJoinsEmployeeWithWorkspaceData() throws Exception {
        InfraiPropertyClient client = mock(InfraiPropertyClient.class);
        when(client.addDomain("oakproperty.example")).thenReturn(json.readTree("{\"zone_id\":\"zone-4\"}"));
        when(client.verifyDomain("oakproperty.example")).thenReturn(json.readTree("{\"verified\":true}"));
        var service = new PropertyWorkspaceService(client, "_property-workspace");
        var input = new PropertyWorkspaceService.Enrollment("oakproperty.example", "lea@oakproperty.example",
                "Lea", "proof-123", List.of(), List.of(), List.of());

        assertEquals("joined", service.enroll(input).state());
        verify(client).createUser(eq("lea@oakproperty.example"), eq("Lea"), argThat(data -> data.get("domain").equals("oakproperty.example")));
    }
}
