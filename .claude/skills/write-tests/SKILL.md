---
name: write-tests
description: Escreve testes automatizados para o Brazil Bank seguindo o padrão do projeto (JUnit 6, Mockito, AssertJ, Java 25) — unitários para domain/application e @WebMvcTest para controllers. Use quando o usuário pedir testes, cobertura, ou ao criar/alterar policies, use cases, entidades e controllers.
argument-hint: <classe ou pacote a testar>
---

# Escrever testes

Alvo: `$ARGUMENTS` (se vazio, pergunte ou priorize classes sem teste em `domain` e `application`).

Dependências já disponíveis via `spring-boot-starter-test`: JUnit 5, Mockito, AssertJ, MockMvc. Não adicione bibliotecas sem perguntar.

## Onde e como
Espelhe o pacote: `src/main/java/<pkg>/Xxx.java` -> `src/test/java/<pkg>/XxxTest.java`.

| Camada | Tipo de teste | Spring? |
|---|---|---|
| `domain` (entidade, policy, factory) | Unitário puro | Não |
| `application` (UseCaseAdapter) | Unitário com `@ExtendWith(MockitoExtension.class)`, mocks das portas | Não |
| `adapters/inbound/controllers` | `@WebMvcTest(XxxController.class)` + `@AutoConfigureMockMvc(addFilters = false)` + `@MockBean` dos use cases | Sim (fatia web) |
| Banco (locks, restrições, queries, migrations) e fluxo HTTP completo | Classe em `integration/` que estende `IntegrationTest` (PostgreSQL do Testcontainers); corridas com `Simultaneously.run(...)` | Sim (aplicação inteira, precisa do Docker) |

## Padrão
```java
@ExtendWith(MockitoExtension.class)
class CreateCustomerUseCaseAdapterTest {

    @Mock
    private CustomerRepository customerRepository;

    // ... demais mocks

    private CreateCustomerUseCaseAdapter useCase;

    @BeforeEach
    void setUp() {
        useCase = new CreateCustomerUseCaseAdapter(customerRepository, /* ... */);
    }

    @Test
    void shouldCreateCustomerWhenEmailIsNotRegistered() {
        // given
        // when
        // then  -> assertThat(...) (AssertJ)
    }

    @Test
    void shouldThrowExceptionWhenEmailAlreadyExists() {
        assertThatThrownBy(() -> useCase.execute(command))
                .isInstanceOf(/* exceção */)
                .hasMessageContaining("already exists");
        verify(customerRepository, never()).save(any());
    }
}
```

## Regras
- Nome dos métodos: `should<Resultado>When<Condicao>`; blocos `// given // when // then`.
- Um comportamento por teste. Cubra caminho feliz, falhas de regra e **valores-limite**.
- Prefira objetos reais de domínio (construtor da entidade) a mocks de entidades; mocke apenas portas (repositórios) e colaboradores externos.
- Valores monetários no domínio: `Money.of("100.00")` e `isEqualTo(Money.of(...))`. Nos Commands/DTOs: `new BigDecimal("100.00")`.
- Listas de teste com `List.of(...)`; `Arrays.asList` só se a lista tiver `null` (o `List.of` não aceita). Commands e DTOs são `record`: crie com o construtor e leia com `command.accountId()`.
- Record novo com senha, token, CPF ou e-mail: o `SensitiveRecordToStringTest` já o confere; não precisa de teste próprio para o `toString()`.
- Classes e métodos de teste com visibilidade de pacote (JUnit 5).
- Rode `./gradlew test` (e `./gradlew integrationTest`, se mexeu em banco ou concorrência) e mostre o resultado ao usuário. Se um teste revelar um bug, **relate** em vez de ajustar o teste para passar.
