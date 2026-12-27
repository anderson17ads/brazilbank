package br.com.anderson17ads.brazilbank.adapters.inbound.controllers;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.PageResponse;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.SessionResponse;
import br.com.anderson17ads.brazilbank.adapters.inbound.mapper.InboundAuthMapper;
import br.com.anderson17ads.brazilbank.adapters.inbound.mapper.InboundPageMapper;
import br.com.anderson17ads.brazilbank.adapters.inbound.paths.ApiPaths;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.PageDefaults;
import br.com.anderson17ads.brazilbank.adapters.inbound.security.LoggedInCustomerId;
import br.com.anderson17ads.brazilbank.adapters.inbound.security.LoggedInSessionId;
import br.com.anderson17ads.brazilbank.application.usecase.auth.endSession.EndSessionUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.listSessions.ListSessionsUseCase;
import br.com.anderson17ads.brazilbank.domain.credential.ActiveSession;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@Tag(name = "Sessions", description = "Where the customer is logged in, and the logout of each device")
@Validated
@RequestMapping(ApiPaths.AUTH + ApiPaths.AUTH_SESSIONS)
@RestController
public class SessionController {
    private final ListSessionsUseCase listSessionsUseCase;
    private final EndSessionUseCase endSessionUseCase;

    public SessionController(ListSessionsUseCase listSessionsUseCase, EndSessionUseCase endSessionUseCase) {
        this.listSessionsUseCase = listSessionsUseCase;
        this.endSessionUseCase = endSessionUseCase;
    }

    @Operation(summary = "List your open sessions, last used first", description = "One per login that has not "
            + "ended (logout, password change, or 7 days), on any device. The one of this request has `current` true.")
    @ApiResponse(responseCode = "200", description = "Page of sessions", useReturnTypeSchema = true)
    @GetMapping
    public ResponseEntity<PageResponse<SessionResponse>> list(
            @LoggedInCustomerId UUID customerId,
            @LoggedInSessionId UUID currentSession,
            @RequestParam(defaultValue = PageDefaults.FIRST_PAGE)
            @Min(value = 0, message = PageDefaults.PAGE_MESSAGE) int page,
            @RequestParam(defaultValue = PageDefaults.DEFAULT_SIZE)
            @Min(value = PageDefaults.MIN_SIZE, message = PageDefaults.MIN_SIZE_MESSAGE)
            @Max(value = PageDefaults.MAX_SIZE, message = PageDefaults.MAX_SIZE_MESSAGE) int size
    ) {
        PageResult<ActiveSession> sessions = listSessionsUseCase.execute(
                InboundAuthMapper.toListSessionsCommand(customerId, page, size)
        );

        return ResponseEntity.ok(InboundPageMapper.toResponse(
                sessions, session -> InboundAuthMapper.toResponse(session, currentSession)
        ));
    }

    @Operation(summary = "End a session", description = "Logs out the device of that session (a lost phone, say), "
            + "without its refresh token. Its refresh token and its access tokens stop working at once, before they "
            + "expire. Ending the session of this request is the same as the logout.")
    @ApiResponse(responseCode = "204", description = "Session ended")
    @ApiResponse(responseCode = "404", description = "Session not found, already ended, or of someone else")
    @DeleteMapping(ApiPaths.AUTH_SESSION_BY_ID)
    public ResponseEntity<Void> end(@LoggedInCustomerId UUID customerId, @PathVariable UUID id) {
        endSessionUseCase.execute(InboundAuthMapper.toEndSessionCommand(customerId, id));

        return ResponseEntity.noContent().build();
    }
}
