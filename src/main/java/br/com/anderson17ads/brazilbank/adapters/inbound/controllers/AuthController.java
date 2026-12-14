package br.com.anderson17ads.brazilbank.adapters.inbound.controllers;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.LoginRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.auth.LoginResponse;
import br.com.anderson17ads.brazilbank.adapters.inbound.mapper.InboundAuthMapper;
import br.com.anderson17ads.brazilbank.adapters.inbound.paths.ApiPaths;
import br.com.anderson17ads.brazilbank.application.port.AccessToken;
import br.com.anderson17ads.brazilbank.application.usecase.auth.login.LoginUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

@Tag(name = "Authentication", description = "Login with the e-mail and password of a customer")
@RequestMapping(ApiPaths.AUTH)
@RestController
public class AuthController {
    private final LoginUseCase loginUseCase;

    public AuthController(LoginUseCase loginUseCase) {
        this.loginUseCase = loginUseCase;
    }

    @Operation(summary = "Log in", description = "Returns a token that identifies the customer.")
    @ApiResponse(responseCode = "200", description = "Logged in", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Wrong e-mail or password")
    @ApiResponse(responseCode = "422", description = "Invalid e-mail format")
    @SecurityRequirements
    @PostMapping(ApiPaths.AUTH_LOGIN)
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        AccessToken token = loginUseCase.execute(InboundAuthMapper.toCommand(request));

        // A token must not be kept by caches between the client and the server.
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(InboundAuthMapper.toResponse(token));
    }
}
