package example.property;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@SpringBootApplication
@RestController
public class PropertyWorkspaceApplication {
    private final PropertyWorkspaceService service;

    public PropertyWorkspaceApplication(PropertyWorkspaceService service) {
        this.service = service;
    }

    public static void main(String[] args) {
        SpringApplication.run(PropertyWorkspaceApplication.class, args);
    }

    @PostMapping("/workspaces/join")
    public PropertyWorkspaceService.WorkspaceJoin join(@RequestBody PropertyWorkspaceService.Enrollment input) {
        return service.enroll(input);
    }

    @ExceptionHandler(InfraiPropertyClient.InfraiException.class)
    public ResponseEntity<String> infraiError(InfraiPropertyClient.InfraiException error) {
        int status = error.status() >= 400 && error.status() < 500 ? error.status() : 502;
        return ResponseEntity.status(status).body(error.code() + ": " + error.getMessage());
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<String> decisionError(ResponseStatusException error) {
        return ResponseEntity.status(error.getStatusCode()).body(error.getReason());
    }
}
