# Contexto do Projeto — Brazil Bank

## Visão

O **Brazil Bank** simula o back-end de um banco digital. Ele tem três objetivos, nesta ordem:

1. **Aprendizado** — praticar Java (do 8 ao 25, com a migração registrada em `docs/migration/`), Spring Boot, arquitetura hexagonal, SOLID e Clean Code.
2. **Portfólio** — demonstrar, para processos seletivos, capacidade de estruturar um sistema de forma profissional.
3. **Comunidade** — servir de referência para outros devs que estudam arquitetura em Java.

Por isso, cada decisão deve ser **explicável**: se não dá para justificar uma escolha em uma frase, ela provavelmente está complexa demais.

## Domínio atual

### Customer (cliente)
- Campos: `id (UUID)`, `name`, `email (Email)`, `document (Document)`, `phone`, `birthDate`, `createdAt`, `updatedAt`, `deletedAt`.
- Regras:
  - E-mail (`Email`) sempre sem espaços nas pontas e em minúsculas, então `Maria@x.com` e `maria@x.com` são o mesmo e-mail; formato inválido responde 422. O banco também garante a normalização (`CHECK (email = lower(trim(email)))`).
  - E-mail é único (`CheckCustomerAlreadyExistsByEmailPolicy`), garantido também por `UNIQUE` no banco: quem perde uma corrida de cadastros simultâneos recebe o mesmo 422 da policy.
  - Documento (`Document`) é um CPF com dígitos verificadores válidos, aceito com ou sem pontuação e gravado só com os 11 dígitos. Clientes cadastrados antes dessa regra mantêm o documento que tinham (por isso não há `CHECK` de formato no banco).
  - Documento é único (`CheckCustomerAlreadyExistsByDocumentPolicy`), garantido também por `UNIQUE` no banco, como o e-mail.
  - CPF é dado pessoal: `Document.toString()` sai mascarado (`***.982.247-**`) e o driver do banco não registra os valores em caso de erro (`logServerErrorDetail: false`).
  - O cadastro é público (sem token), por isso cada endereço cria no máximo 10 clientes por hora (`rate-limit.signup`, contado no Redis como o do login): sem isso, um endereço criaria linhas sem fim. Uma família ou um escritório se cadastrando juntos fica bem abaixo disso.
  - Um cliente só consulta os próprios dados (`CheckCustomerAccessPolicy`); qualquer outro id responde 404. Não existe listagem de clientes: ela exporia os dados de todos, e só faria sentido com um perfil de administrador.
- Cache: o cliente lido por id fica 10 minutos no Redis (`CachingCustomerRepository`, `cache.customers.time-to-live`). Os dados mudam pouco, e uma cópia um pouco velha não quebra nenhuma regra. As verificações de existência (e-mail, CPF, id) e o lock sempre vão ao banco. Gravar o cliente escreve a versão nova no cache, depois do commit; a leitura que vem do banco só preenche uma chave vazia (`putIfAbsent`, `SET NX`). Assim, uma leitura que começou antes de uma alteração e terminou depois não devolve a versão velha ao cache (a corrida clássica do *cache-aside*). Sobra o tempo de vida como rede de segurança para duas alterações do mesmo cliente no mesmo instante, ou uma escrita perdida com o Redis fora. O Redis guarda dados pessoais, por isso só aceita TLS (a API confere o certificado) e só o usuário da API (`brazilbank`, com a senha `REDIS_PASSWORD`, obrigatória como o `JWT_SECRET`), que alcança só as chaves do cache e do limite, com os comandos que eles usam: uma senha vazada não apaga tudo nem reconfigura o Redis (`redis/redis.conf`). E o valor vai cifrado (AES-256-GCM, `CacheCipher`, chave `CACHE_ENCRYPTION_KEY`, fora do Redis): a senha vazada, ou uma cópia da memória, não lê o e-mail nem o CPF. Dentro do valor cifrado vão o id do cliente e a validade da cópia (`valid_until`): quem escreve no Redis não põe os dados de um cliente na chave de outro (a API os mostraria à pessoa errada), nem deixa uma versão velha para sempre; um valor assim é tratado como ausente, apagado e lido do banco. Se o Redis parar, a leitura vai ao banco depois de 200 ms; quando metade das últimas chamadas ao cache falha, um *circuit breaker* para de tentar o Redis por 10 segundos (`cache.circuit-breaker.open-for`), e as leituras vão direto ao banco, sem esperar. Depois, uma leitura testa o Redis de novo. Um valor ilegível não conta como falha do Redis. O alerta `CacheUnavailable` (`warning`) avisa quando o cache fica desligado por 5 minutos.
- Casos de uso: criar, buscar por id.

### Account (conta)
- Campos: `id (UUID)`, `number (AccountNumber)`, `balance (Money)`, `customerId`, `type (AccountType)`, `createdAt`, `updatedAt`, `deletedAt`, `version` (lock otimista, como rede de segurança).
- `AccountType`: `CHECKING` (corrente), `SAVINGS` (poupança), `PAYROLL` (salário).
- Regras:
  - O dono é o cliente logado (o id vem do token). Só ele lista, movimenta, encerra e vê o extrato da conta (`CheckAccountOwnerPolicy`); para os outros, ela responde 404 como se não existisse. A conta nunca muda de dono.
  - O cliente precisa existir (`CheckCustomerExistsByUuidPolicy`), garantido também por chave estrangeira `accounts.customer_id → customers.id` (indexada).
  - Máximo de 3 contas **abertas** por cliente (`MaxAccountsPerCustomerPolicy`); contas encerradas não contam. A abertura trava a linha do cliente (`SELECT ... FOR UPDATE`) dentro do `UnitOfWork`, então aberturas simultâneas para o mesmo cliente são feitas uma de cada vez e o limite vale mesmo sob concorrência.
  - Número da conta (`AccountNumber`): 10 dígitos e dígito verificador Luhn (ex.: `0000000001-8`), único por `UNIQUE`. O `AccountNumberPolicy` decide de onde ele vem (sequência do banco, `account_number_seq`); o formato e o dígito são do Value Object. Contas antigas mantêm o número no formato anterior (banco nunca renumera conta). A sequência pode ter buracos (aberturas que falham após gerar o número), o que é normal.
  - Saldo inicial não pode ser negativo.
  - Depósito e saque: valor maior que zero e com no máximo 2 casas decimais; atualizam `updatedAt`.
  - Saque: só até o saldo disponível (sem cheque especial). O banco também recusa saldo negativo (`CHECK (balance >= 0)`).
  - Limite de cheque especial, se um dia existir, entra como Policy.
  - Depósito, saque e transferência travam a conta (lock pessimista, `SELECT ... FOR UPDATE`): operações simultâneas na mesma conta esperam a vez em vez de falhar. A transferência trava as duas contas, sempre na mesma ordem.
  - A `version` (lock otimista) continua como rede de segurança: uma alteração sem lock que encontre a conta modificada falha com 409 em vez de sobrescrever o saldo.
- Encerramento (`DELETE /accounts/{id}`, `account.close()`): *soft delete* que marca `deletedAt`.
  - Só com saldo **zero** (`AccountHasBalanceException`, 422); o banco também garante (`CHECK (deleted_at IS NULL OR balance = 0)`).
  - Conta encerrada não aceita depósito, saque, transferência (origem ou destino) nem novo encerramento (`AccountClosedException`, 422). O extrato continua disponível.
  - Trava a conta como as demais operações de saldo: encerramento e depósito simultâneos nunca deixam conta encerrada com saldo.
- Rendimento da poupança (`SavingsYieldPolicy`, `account.earnsYieldOn(dia)`):
  - Toda conta `SAVINGS` aberta rende por dia: saldo do fim do dia × taxa diária (`savings.yield.daily-rate`, cerca de 0,5% ao mês). A fração de centavo é descartada (arredonda para baixo): o banco nunca paga dinheiro que não existe. Saldo pequeno pode render zero, e aí nada é gravado.
  - Só rende quem já existia no dia: uma conta aberta hoje não rende por ontem. Conta encerrada e conta de outro tipo não rendem. Uma conta encerrada hoje também perde o rendimento de ontem, se ainda não tinha sido pago: pagá-lo deixaria saldo numa conta encerrada.
  - Saldo do fim do dia (`EndOfDayBalancePolicy`): o saldo atual menos tudo o que conta para depois do dia (um depósito desta manhã é tirado, um saque é devolvido). Funciona para conta sem nenhuma transação, que ainda tem o saldo da abertura. É calculado depois do lock: um depósito no mesmo instante espera a vez.
  - Data-valor (`transaction.getValueDate()`): uma transação conta no dia em que foi feita, menos o rendimento, que conta no dia a que se refere. Dois dias atrasados pagos juntos hoje: o rendimento do primeiro entra no saldo do fim do segundo, que rende sobre ele.
  - Custo: lê as transações da conta feitas depois do dia (índice `account_id, created_at`). No dia a dia, só as de hoje; um dia antigo pago à mão lê todas desde então.
  - Pago como uma transação `YIELD` com o dia a que se refere (`yield_date`). Cada conta recebe no máximo um rendimento por dia: consulta depois do lock e `UNIQUE (account_id, yield_date)`.
  - Simplificação: a poupança real paga uma vez por mês, no "aniversário" da conta, com TR. Aqui o rendimento é diário, sobre o saldo do fim de cada dia.
  - Quem paga é o job `savingsYieldJob` (Spring Batch), não um cliente: por isso o comando não tem `customerId` nem passa pelo `CheckAccountOwnerPolicy`.
- Job do rendimento (`savingsYieldJob`):
  - Um *run* por dia de rendimento; o dia é o parâmetro do job. O Spring Batch recusa rodar de novo um dia já concluído, e um dia que falhou recomeça do último bloco gravado.
  - Lê os ids das contas elegíveis em ordem de id, 100 por vez ("depois do id X", índice parcial `accounts_open_savings_idx`), e paga cada uma. Cada bloco de 100 é uma transação de banco, gravada junto com a posição do leitor.
  - Sem *skip*: uma conta que falha para o job, para ninguém ficar sem o rendimento sem perceber.
  - O agendador roda a cada hora e paga os dias devidos até ontem, do mais antigo para o mais novo, no máximo 7 dias para trás. Para no primeiro dia que não termina: nenhum dia é pulado.
  - Duas instâncias da API disparando o mesmo dia: o banco deixa só uma criar o *run* (`UNIQUE` do Spring Batch); a outra desiste e tenta na hora seguinte.
  - Monitoramento: `brazilbank_savings_yield_behind_days` (dias devidos) e o alerta `SavingsYieldLate`.
  - Processo que morre no meio (ex.: `kill -9`, máquina desligada) deixa o *run* como `STARTED` para sempre, e o Spring Batch recusaria repetir o dia. O `InterruptedJobRecovery` (1 minuto depois de subir e a cada 5 minutos) marca como `FAILED` todo *run* sem nada gravado há mais de 10 minutos (`jobs.recovery.stale-after`); a próxima tentativa do agendador continua do último bloco gravado. Um *run* vivo, de outra instância, grava a cada bloco e não é tocado; se gravar entre a leitura e a marcação, a versão do registro denuncia e ele também é deixado em paz.
  - Gatilho manual: `POST /actuator/jobs/savingsYieldJob` com `{"date": "2026-12-10"}` (sem data, ontem) paga um dia específico, inclusive um com mais de 7 dias de atraso. Só dias que já terminaram (hoje responde 400). Repetir um dia pago não paga de novo: o Spring Batch responde que já terminou. Só um operador roda ou consulta um job (HTTP Basic); sem ele, 401. Cada operador tem a sua conta, uma linha com o hash BCrypt da senha no arquivo `operators.htpasswd` (`JOBS_OPERATORS_FILE`), e o log de cada job rodado à mão diz quem pediu (`operator=maria`).
  - O gatilho não espera o job terminar: responde 202 com o `execution_id`, e `GET /actuator/jobs/savingsYieldJob/{executionId}` diz como a execução está (`STARTED`, `COMPLETED`, `FAILED`), com início e fim. O pagamento roda numa *thread* própria; os agendadores continuam esperando o fim, porque precisam do resultado para decidir o dia seguinte.
- Casos de uso: criar, listar as do cliente, depositar, sacar, encerrar, pagar o rendimento do dia (job), listar as contas que rendem (job).

### Limpeza (`cleanupJob`)
- Todo dia às 03:15, apaga o que já não serve, tabela por tabela (um *step* cada):
  1. `outbox_events` enviados há mais de 7 dias (índice parcial `outbox_events_published_at_idx`, V28).
  2. `login_attempts` inativas.
  3. `refresh_tokens` de sessões que terminaram (`expires_at`, índice `refresh_tokens_expires_at_idx`).
  4. `trusted_devices` esquecidos, sem login há 90 dias (`expires_at`, índice `trusted_devices_expires_at_idx`).
  5. `password_resets` vencidos (`expires_at`, índice `password_resets_expires_at_idx`).
  6. Histórico do Spring Batch (`batch_*`) de execuções terminadas há mais de 90 dias. Execuções em andamento nunca.
- Apaga em lotes de 1.000 (`cleanup.batch-size`), cada lote numa transação curta.
- Roda no máximo uma vez por dia (o dia é o parâmetro do job). Um dia que falha não é repetido: no dia seguinte, tudo o que estiver velho é apagado, inclusive o que ficou para trás (apagar de novo não faz mal).
- Monitoramento: `brazilbank_cleanup_last_run_age_days` (dias desde a última limpeza que terminou: 1 durante o dia, 0 depois da execução) e o alerta `CleanupLate` (`warning`), quando uma noite é perdida. Uma falha não é urgente (as tabelas crescem devagar), mas sem o alerta só apareceria no log.
- Gatilho manual: `POST /actuator/jobs/cleanupJob` (sem data, hoje), por exemplo depois de uma noite perdida. Responde 202 com o `execution_id`, como o do rendimento.
- Casos de uso: apagar eventos enviados, apagar tentativas de login inativas.

### Transaction (transação)
- Registro imutável do histórico de uma conta (base do extrato). Nunca é alterado nem apagado: correções viram novas transações.
- Campos: `id`, `accountId`, `type (TransactionType)`, `amount`, `balanceAfter` (saldo logo após a operação), `createdAt`, `transferId` (só nas pernas de transferência), `idempotencyKey` (só em depósitos e saques), `yieldDate` (só em rendimentos: o dia a que se refere).
- `TransactionType`: `DEPOSIT`, `WITHDRAWAL`, `TRANSFER_OUT`, `TRANSFER_IN`, `YIELD` (rendimento da poupança).
- Invariante: o saldo da conta é igual ao saldo inicial mais as entradas (`DEPOSIT`, `TRANSFER_IN`, `YIELD`) menos as saídas (`WITHDRAWAL`, `TRANSFER_OUT`).
- O saldo da conta e a transação são gravados na mesma transação de banco (`UnitOfWork`).
- Idempotência: depósito e saque exigem o cabeçalho `Idempotency-Key`, com as mesmas regras da transferência (ver abaixo). A chave vale por conta e para qualquer tipo de operação: usar num saque a chave de um depósito responde 422. As pernas de transferência não têm chave, porque ela pertence à `Transfer` (`CHECK` no banco).
- Extrato: `GET /accounts/{id}/transactions?size=&cursor=`, do mais recente para o mais antigo (`created_at DESC, id DESC`, coberto pelo índice `transactions(account_id, created_at DESC, id DESC)`). `size` padrão 20, máximo 100. Conta inexistente responde 404, não página vazia.
  - Paginação por cursor (*keyset*): cada página começa logo depois da última transação da anterior (`(created_at, id) < (x, y)`), e o banco começa a ler ali, pelo índice. A página 5.000 custa o mesmo que a primeira, e uma transação nova no meio da leitura não faz a página seguinte repetir uma linha. Não há total nem salto para a página N.
  - O cursor (`next_cursor`) é opaco (Base64 do `created_at` com o `id`): o cliente só devolve o que recebeu. Cursor alterado responde 400. Ele não é segredo: um cursor forjado só muda onde a página começa, dentro da conta da URL, que passa pelo `CheckAccountOwnerPolicy`.
  - Uma linha a mais é pedida para saber se existe próxima página, sem `count(*)`.
- Casos de uso: listar (extrato), buscar uma transação da conta (`GET /accounts/{id}/transactions/{transactionId}`; transação de outra conta responde 404).

### Transfer (transferência)
- Movimentação de dinheiro entre duas contas. Imutável: nunca é alterada nem desfeita (estorno seria uma nova transferência no sentido contrário).
- Campos: `id`, `sourceAccountId`, `targetAccountId`, `amount`, `idempotencyKey`, `createdAt` (marcado pela própria entidade ao nascer).
- Regras:
  - Origem e destino precisam existir e ser contas diferentes. A origem precisa ser do cliente logado; o destino pode ser de qualquer pessoa.
  - Só quem enviou e quem recebeu consultam a transferência (`CheckTransferParticipantPolicy`); para os outros, 404.
  - Valor segue as regras de saque/depósito (maior que zero, no máximo 2 casas) e não pode passar do saldo da origem.
  - Gravada como um registro em `transfers` e duas transações ligadas por `transfer_id`: `TRANSFER_OUT` na origem e `TRANSFER_IN` no destino, tudo no mesmo `UnitOfWork`.
  - As duas contas são travadas (`SELECT ... FOR UPDATE`) **sempre em ordem crescente de id**, seja qual for o sentido: assim duas transferências opostas (A → B e B → A) não entram em deadlock.
- Idempotência: o cliente envia o cabeçalho obrigatório `Idempotency-Key` (UUID), que identifica a transferência que ele quer fazer.
  - Repetir a requisição com a mesma chave devolve a transferência original (mesmo 201 e mesmo corpo), sem mover dinheiro de novo.
  - A mesma chave com outro destino ou valor responde 422 (`IdempotencyKeyReusedException`).
  - A chave vale por conta de origem (`UNIQUE (source_account_id, idempotency_key)`) e é consultada **depois** de travar as contas: requisições simultâneas com a mesma chave esperam a vez e encontram a transferência já gravada.
  - Uma transferência recusada (ex.: saldo insuficiente) não grava a chave: a mesma chave pode ser usada na nova tentativa.
- Evento `TransferCompletedEvent` (`transfer.completed`): gravado na tabela `outbox_events` na mesma transação de banco da transferência, então existe evento se, e somente se, existe transferência. Repetir a mesma chave não gera outro evento. O envio é feito depois, em segundo plano (ver Notification).
- Invariante: transferências não criam nem destroem dinheiro (a soma dos saldos não muda).
- Casos de uso: criar, buscar por id.

### Notification (notificação)
- Aviso a um cliente sobre uma transferência: um para quem enviou (`TRANSFER_SENT`) e um para quem recebeu (`TRANSFER_RECEIVED`). Imutável. O envio é simulado: fica gravado na tabela `notifications`.
- Campos: `id`, `customerId`, `transferId`, `type`, `message`, `createdAt`.
- Caminho do evento:
  1. A cada 5 segundos, o `OutboxScheduler` envia os eventos pendentes ao RabbitMQ, em lotes de até 100, e só os marca (`published_at`) depois que o RabbitMQ confirma que os guardou. As linhas são lidas com `FOR UPDATE SKIP LOCKED`, então duas instâncias da aplicação não enviam o mesmo lote.
  2. A *exchange* `brazilbank.events` entrega o evento à fila `notification.transfer-completed`.
  3. O `TransferNotificationListener` chama o `NotifyTransferUseCase`, que grava as duas notificações.
- Se o RabbitMQ estiver fora do ar, as transferências continuam funcionando e os eventos esperam na tabela.
- Uma mensagem pode chegar mais de uma vez (ex.: queda entre enviar e marcar). A repetição não gera outra notificação: o use case consulta antes, e o `UNIQUE (transfer_id, type)` garante sob concorrência.
- Mensagem que falha 3 vezes vai para `notification.transfer-completed.dlq` e não bloqueia as demais. O alerta `DeadLetterQueueNotEmpty` dispara quando há mensagem nela.
- Monitoramento do outbox: `brazilbank_outbox_events_pending` (quantos esperam) e `brazilbank_outbox_oldest_pending_age_seconds` (há quanto tempo espera o mais antigo). O alerta `OutboxStalled` olha a idade, não a quantidade: muitos eventos podem ser só um momento de pico, mas um evento esperando mais de 60 s significa que o envio parou.
- Limpeza: eventos enviados há mais de 7 dias são apagados pelo job de limpeza (`cleanup.outbox-retention`). Os pendentes nunca são apagados.
- *Tracing*: o evento guarda o `traceparent` (W3C) da operação que o gravou (`outbox_events.trace_parent`, V30), e o envio continua esse *trace* (`OutboxTracing`). No Jaeger, a transferência e a notificação aparecem num *trace* só; o intervalo antes do *span* `outbox transfer.completed` é o tempo que o evento esperou no outbox.
- Consulta: `GET /customers/{id}/notifications?size=&cursor=`, da mais recente para a mais antiga, só com as do próprio cliente. O id de outro cliente responde 404. Paginada por cursor, como o extrato (índice `notifications (customer_id, created_at DESC, id DESC)`).
- Casos de uso: notificar transferência, publicar eventos pendentes, listar por cliente.

### Credential (credencial)
- O que prova a identidade de um cliente: `customerId`, `passwordHash`, `createdAt`, `updatedAt` (última troca de senha). Fica separada do `Customer` para que ler um cliente nunca carregue o hash da senha.
- Criada junto com o cliente, no mesmo `UnitOfWork`: não existe cliente novo sem senha. Clientes cadastrados antes dessa regra não têm credencial: entram depois de criar a senha pela recuperação.
- Senha (`Password`): mínimo de 8 caracteres e máximo de 72 bytes (o BCrypt ignora o que passar disso). Só o hash é gravado.
- Login (`POST /auth/login`): e-mail e senha começam uma sessão e devolvem dois tokens:
  - o de acesso, JWT assinado, válido por 15 minutos (`auth.token.expiration`), que carrega só o id do cliente e vai em toda requisição;
  - o de renovação (*refresh token*, `RefreshToken`): 256 bits aleatórios, que só servem para pedir o próximo token de acesso. O banco guarda só o SHA-256 dele (`refresh_tokens`). A sessão dura 7 dias desde o login (`auth.refresh-token.session-duration`).
  - Senha errada e e-mail desconhecido respondem o mesmo 401, em tempo parecido: assim ninguém descobre quem é cliente.
  - Limite de tentativas (`LoginAttempts`): 5 falhas com o mesmo e-mail em 15 minutos travam o e-mail por 15 minutos. Durante a trava, nem a senha certa entra (senão o chute continuaria) e a resposta é 429 com `Retry-After`. Um login certo zera as falhas.
  - A trava vale igual para e-mails que não são clientes, então não revela quem é cliente. A tabela `login_attempts` guarda o SHA-256 do e-mail, nunca o e-mail.
  - Limite por endereço (`RateLimitInterceptor`, `rate-limit.login`): mais de 30 logins do mesmo endereço em 15 minutos respondem 429 com `Retry-After`, sejam quais forem os e-mails. Pega quem testa poucas senhas em muitos e-mails, que a trava por e-mail não vê. IPv6 conta pela rede (/64), porque quem tem IPv6 costuma ter bilhões de endereços. A recusa vem antes do caso de uso: não conta como falha do e-mail. Contado no Redis (o mesmo para todas as instâncias), com o hash do endereço; sem o Redis, o limite deixa passar e a trava por e-mail continua.
  - Aparelho confiável (`TrustedDevice`): o login certo devolve também um token de aparelho (256 bits aleatórios; o banco guarda só o SHA-256, em `trusted_devices`). Enviado nos logins seguintes do mesmo cliente, ele faz o login contar as falhas no aparelho, não no e-mail: quem sabe o e-mail de alguém e o trava de propósito com 5 senhas erradas não tira o cliente dos aparelhos que ele já usa. O aparelho tem a mesma regra do e-mail (`LoginFailures`: 5 falhas em 15 minutos travam por 15 minutos), só para ele. Quem não tem o token (um ladrão, ou o cliente num aparelho novo) continua sob a trava do e-mail, que vale para todos juntos: chutar de muitos lugares continua limitado. É a técnica dos *device cookies* da OWASP.
    - O token de outro cliente, de um aparelho esquecido ou desconhecido não muda nada: o login é igual a um sem token. Um e-mail que não é de cliente nunca tem aparelho, então a resposta continua igual para todos.
    - O aparelho é lembrado por 90 dias depois do último login com ele (`auth.trusted-device.remember-for`); a troca e a recuperação de senha esquecem todos os aparelhos do cliente. Um token de aparelho não dá acesso (a senha continua sendo pedida), mas daria a quem já soube a senha antiga um limite de chutes só dele.
    - Logins simultâneos do mesmo aparelho travam a linha dele (`SELECT ... FOR UPDATE`) e esperam a vez: cada falha é contada. A troca de senha esquece os aparelhos antes de revogar as sessões: se um login pelo aparelho estiver em andamento, ela espera por ele, e a sessão que ele criou é revogada em seguida.
  - Linhas inativas (sem trava e sem falhas dentro da janela, `LoginAttempts.isInactiveAt`) são apagadas pelo job de limpeza: um e-mail sem linha se comporta igual, então apagar não enfraquece o limite. A limpeza pula as linhas que um login está usando (`SKIP LOCKED`); se apagar uma linha entre o `INSERT` e o lock de um login, o login a cria de novo.
  - Tentativas simultâneas com o mesmo e-mail travam a linha (`SELECT ... FOR UPDATE`) e esperam a vez: cada falha é contada. A falha é gravada antes de o erro ser lançado, fora do `UnitOfWork`; lançado dentro dele, desfaria a própria contagem.
- Troca de senha (`PUT /auth/password`, `credential.changePassword`): o cliente logado confirma a senha atual e escolhe uma nova.
  - A nova senha segue as regras do `Password` e precisa ser diferente da atual (`SamePasswordException`, 422).
  - Senha atual errada responde 422 (`WrongCurrentPasswordException`), não 401: o token está certo, e um 401 faria o cliente achar que a sessão acabou.
  - A senha atual errada conta como uma falha de login do e-mail do cliente, no mesmo `LoginAttempts`. Sem isso, quem roubasse um token poderia chutar a senha aqui sem limite e ficar com a conta depois que o token vencesse. Com o e-mail travado, a troca também responde 429.
  - Trocas simultâneas esperam a vez no lock das tentativas do e-mail: a segunda lê a credencial só depois de a primeira gravar, e encontra a senha atual já trocada.
  - A troca encerra todas as sessões do cliente (todos os *refresh tokens*), inclusive a deste aparelho: quem roubou um token o perde, e todo aparelho entra de novo com a senha nova. Os tokens de acesso já emitidos, inclusive o desta requisição, são recusados na hora.
- Renovação (`POST /auth/refresh`): o *refresh token* devolve um token de acesso novo e o próximo *refresh token* da mesma sessão (rotação). Cada um vale uma vez.
  - Um *refresh token* usado de novo quer dizer que dois clientes o têm, um deles provavelmente um ladrão, e não há como saber qual: a sessão inteira é encerrada (`family_id`), e o cliente de verdade só precisa entrar de novo. As outras sessões (outros aparelhos) continuam.
  - A sessão não fica mais longa a cada renovação: todos os tokens dela vencem no mesmo instante, 7 dias depois do login. Um token roubado e renovado sem parar também morre ali.
  - Desconhecido, usado, revogado ou vencido respondem o mesmo 401, sem dizer qual.
  - Duas renovações simultâneas com o mesmo token: a segunda encontra o token já usado e encerra a sessão. É o preço da regra (um cliente que repete a requisição por falha de rede perde a sessão); uma tolerância de alguns segundos seria o próximo passo, se isso incomodar.
- Saída (`POST /auth/logout`): encerra a sessão do *refresh token*, só neste aparelho. Responde 204 mesmo para um token desconhecido ou já encerrado, sem revelar nada. Não pede o token de acesso, que pode já ter vencido.
- Sessão encerrada recusa o token de acesso na hora: o token leva o id da sessão (claim `sid`, o `family_id` dos *refresh tokens*), e cada requisição pergunta se ela foi encerrada (`ActiveSessionValidator` → `CheckSessionActiveUseCase`). Vale para a saída, a troca e a recuperação de senha e o reuso de um *refresh token* (o ladrão perde também o token de acesso que já tinha conseguido). Token sem sessão, ou com uma que não é um id, é recusado.
  - A sessão, e não cada token (`jti`): a saída recebe só o *refresh token*, sem saber quais tokens de acesso foram emitidos, e uma sessão tem vários válidos ao mesmo tempo (um por renovação). A pergunta só é feita depois de conferidas a assinatura e a validade: um token vencido ou forjado não custa consulta.
  - A verdade é o banco (`refresh_tokens.revoked_at`, índice `refresh_tokens_family_id_idx`), e a resposta fica 1 minuto no Redis (`cache.session-revocations.time-to-live`, `CachingRefreshTokenRepository`): cada sessão custa no máximo uma consulta por minuto. Encerrar a sessão grava "encerrada" no cache depois do commit, e a leitura do banco só preenche uma chave vazia (`SET NX`), como no cache do cliente: uma resposta "ativa" lida antes do encerramento não volta por cima dele.
  - O Redis não guarda nada em disco e descarta chaves quando enche; com ele fora, o *circuit breaker* manda todas as perguntas ao banco. Em nenhum desses casos uma sessão encerrada entra. Sobra um caso: o Redis falhar justamente na gravação de "encerrada", com "ativa" no cache, deixa a sessão entrar por até 1 minuto.
  - Uma renovação em andamento durante a saída termina antes (lock da credencial), e o token de acesso que ela emitiu é da sessão encerrada: é recusado também.
- Recuperação de senha (`PasswordReset`), para quem esqueceu a senha, em dois passos sem token:
  - `POST /auth/password-reset`: um código de 8 dígitos vai para o e-mail, se ele for de um cliente. A resposta é sempre 202, e o tempo dela não muda: o código é gerado e o hash calculado para qualquer e-mail, e o e-mail sai depois, noutra *thread*. Assim ninguém descobre quem é cliente.
  - `POST /auth/password-reset/confirm`: e-mail, código e senha nova. Código errado, vencido, usado, tentado demais ou e-mail desconhecido respondem o mesmo 422.
  - O código vale uma vez, por 15 minutos, e aceita 5 tentativas erradas: depois disso, nem o certo entra. Um código novo pode ser pedido uma vez por minuto e substitui o anterior (uma linha por cliente). Sem a pausa, qualquer um encheria a caixa de entrada de um cliente.
  - O código é curto (alguém digita), por isso o banco guarda o hash BCrypt, lento, e não o SHA-256: 100 milhões de códigos cabem em menos de um segundo de SHA-256, e quem lesse a tabela acharia o código antes de ele vencer.
  - Quem lê o e-mail do cliente prova ser o cliente, como quem sabe a senha atual: a recuperação encerra todas as sessões (como a troca) e apaga as falhas de login do e-mail (senão quem travou o e-mail chutando senhas continuaria impedindo o cliente de entrar). Para o cliente sem credencial, ela cria a credencial.
  - Tentativas simultâneas com o mesmo código esperam a vez no lock da linha do pedido: cada erro é contado, e o código certo passa uma vez só. O primeiro pedido de um cliente ainda não tem linha para travar, então o pedido trava antes o cliente.
  - Limite por endereço (`rate-limit.password-reset`): 20 pedidos e códigos somados, a cada 15 minutos, como o do login.
  - O e-mail sai pelo SMTP (`SmtpPasswordResetSenderAdapter`): localmente, o Mailpit do `docker-compose`, que mostra as mensagens em `localhost:8025`. O log nunca tem o endereço nem o código.
- Renovação, saída, troca de senha e recuperação mexem nos *refresh tokens* do mesmo cliente. Todas travam antes a credencial dele (`credentialRepository.lockByCustomerId`, a linha "dona" dos tokens) e só então o token, sempre nessa ordem: uma esperando a outra, um token criado numa renovação nunca escapa da revogação de uma troca de senha feita no mesmo instante, e nenhuma espera a outra em círculo (*deadlock*).
- Todos os endpoints exigem o token (`Authorization: Bearer <token>`), menos o cadastro, o login, a renovação, a saída, a recuperação de senha e a documentação (a renovação e a saída têm a própria prova, o *refresh token*; a recuperação, o código enviado por e-mail). Sem token válido, a resposta é 401.
  - O token é aceito se foi assinado com a nossa chave, emitido por esta aplicação e não venceu (com 1 minuto de tolerância para relógios diferentes). O servidor não guarda sessão.
- O id do cliente logado sai do token e chega aos casos de uso pelo `Command`. Ele nunca é lido do corpo ou da URL, que qualquer um pode escrever.
- Casos de uso: entrar (login), com limite de tentativas por e-mail e por aparelho confiável; renovar o token de acesso; sair; trocar a senha; pedir o código de recuperação; trocar a senha com o código; apagar os *refresh tokens* de sessões encerradas, os aparelhos esquecidos e os códigos vencidos (job).

### Linguagem ubíqua

| Termo | Significado |
|---|---|
| Customer | Pessoa titular de uma ou mais contas |
| Account | Conta bancária com saldo, pertencente a um Customer |
| Balance | Saldo da conta, sempre `Money` |
| Account number | Value Object do número da conta: `fromSequence` cria um novo, `restore` reconstrói um já gravado (inclusive no formato antigo) |
| Document | Value Object do CPF do cliente: validado pelos dígitos verificadores, comparado por valor e mascarado ao virar texto |
| Email | Value Object do e-mail do cliente: normalizado, validado no formato e comparado por valor |
| Money | Value Object de dinheiro (BRL): imutável, no máximo 2 casas, comparado por valor |
| Policy | Regra de negócio isolada e reutilizável |
| Use Case | Uma ação que o sistema oferece (ex.: abrir conta) |
| Command | Dados de entrada de um Use Case |
| Transaction | Movimentação registrada no histórico da conta (depósito, saque, transferência) |
| Deposit | Entrada de dinheiro numa conta |
| Withdrawal | Saída de dinheiro de uma conta, limitada ao saldo disponível |
| Transfer | Movimentação de uma conta de origem para uma de destino; gera uma transação em cada conta |
| Encerramento (close) | Fim da conta: sem saldo, sem novas movimentações, histórico preservado (*soft delete*) |
| Idempotência | Repetir a mesma requisição tem o mesmo efeito de fazê-la uma vez só |
| Lock pessimista | Travar a linha no banco antes de alterá-la: quem chega depois espera a vez |
| Balance after | Saldo da conta logo após uma transação |
| Data-valor (value date) | Dia para o qual uma transação conta: o dia em que foi feita, ou, no rendimento, o dia a que se refere |
| Extrato (statement) | Histórico paginado das transações de uma conta, do mais recente para o mais antigo |
| Evento de domínio | Algo que já aconteceu e pode interessar a outros (ex.: `TransferCompletedEvent`); nome sempre no passado |
| Outbox | Tabela onde o evento é gravado junto com a mudança, para ser enviado depois sem risco de se perder |
| Exchange / fila | No RabbitMQ, quem publica envia à *exchange*, que entrega uma cópia a cada fila interessada |
| Dead letter queue (DLQ) | Fila das mensagens que falharam em todas as tentativas, guardadas para investigação |
| Credential | O que prova a identidade do cliente; guarda só o hash da senha |
| Login attempts | Falhas de login de um e-mail; muitas em pouco tempo travam o e-mail por um tempo |
| Trusted device (aparelho confiável) | Aparelho onde o cliente já entrou com a senha certa; com o token dele, o login conta as falhas no aparelho e não é travado pela trava do e-mail |
| Yield (rendimento) | O que uma conta poupança ganha por dia sobre o saldo; vira uma transação `YIELD` |
| Job | Processamento em lote do Spring Batch (ex.: `savingsYieldJob`); cada execução para um conjunto de parâmetros (o dia) é um *run* |
| Cursor (*keyset*) | Posição numa lista ("depois da transação X"), devolvida pela API para pedir a página seguinte; substitui o número da página |
| Chunk (bloco) | Grupo de itens processados e gravados numa mesma transação de banco; se falha, só ele é refeito |
| Access token | Prova assinada de que o cliente fez login, enviada nas requisições seguintes; curta (15 minutos) e impossível de cancelar |
| Refresh token | Segredo que pede o próximo access token sem a senha; vale uma vez e pode ser revogado |
| Sessão (family) | Os refresh tokens de um mesmo login, que terminam juntos (7 dias depois do login, no logout, na troca de senha ou num reuso); os tokens de acesso dela levam o id dela (`sid`) e são recusados quando ela termina |
| Rotação | Trocar o refresh token a cada uso: o usado deixa de valer, e usá-lo de novo denuncia o roubo |
| Password reset (recuperação) | Troca da senha sem a atual, provada por um código de uso único enviado ao e-mail do cliente |
| Unit of Work | Conjunto de gravações que acontece por inteiro ou não acontece |

## Roadmap (sugestão de evolução)

Ordem pensada para aprender um conceito novo a cada etapa:

1. **Base sólida**
   - Testes unitários para policies e use cases existentes.
   - Exceções de domínio específicas (`CustomerNotFoundException`, `CustomerAlreadyExistsException`...) no lugar de `IllegalStateException`.
   - ~~Migrations com **Flyway** (substituir `ddl-auto: update`).~~ Feito.
   - ~~Documentação da API com **springdoc-openapi** (versão 1.x, compatível com Boot 2.7).~~ Feito.
2. **Operações bancárias**
   - ~~Depósito (`Transaction` como novo módulo).~~ Feito.
   - ~~Saque (sem saldo negativo).~~ Feito.
   - ~~Transferência entre contas.~~ Feito.
   - ~~Value Objects: `Money`, `AccountNumber`, `Email` e `Document` (CPF).~~ Feito.
   - Saldo alterado apenas por métodos do domínio (~~`account.deposit(amount)`~~ e ~~`account.withdraw(amount)`~~ feitos).
   - ~~Controle de concorrência com lock pessimista nas operações de saldo (e `@Version` como rede de segurança) e transação via `UnitOfWork`.~~ Feito.
   - ~~Idempotência de transferências (chave de idempotência).~~ Feito.
   - ~~Idempotência de depósitos e saques, com a mesma solução.~~ Feito.
3. **Alto volume de processamento**
   - ~~Extrato paginado (`GET /accounts/{id}/transactions`).~~ Feito.
   - ~~Processamento assíncrono com mensageria (RabbitMQ)~~ Feito, a partir da notificação de transferência concluída:
     - ~~Outbox: evento gravado junto com a transferência.~~ Feito.
     - ~~Envio dos eventos ao RabbitMQ e consumidor da notificação.~~ Feito.
     - ~~Consulta das notificações pela API (`GET /customers/{id}/notifications`).~~ Feito.
   - Processamento em lote com **Spring Batch**:
     - ~~Rendimento diário da poupança, em blocos, com reinício de onde parou.~~ Feito.
     - ~~Limpeza periódica (outbox enviado, `login_attempts`, histórico do batch).~~ Feito (`cleanupJob`).
     - Fechamento de fatura (quando houver cartão).
   - ~~Cache (Redis) para consultas frequentes.~~ Feito, a partir do cliente por id.
   - Observabilidade:
     - ~~Actuator: saúde (liveness e readiness) e métricas no formato do Prometheus, numa porta interna.~~ Feito.
     - ~~Prometheus + Grafana no `docker-compose`, com painel, alertas e métricas de negócio (transferências, outbox pendente, DLQ).~~ Feito.
     - ~~Alertmanager: enviar os alertas por e-mail, conforme a gravidade.~~ Feito.
     - ~~Logs estruturados (JSON), com `request_id` por requisição e log de acesso.~~ Feito.
     - ~~*Tracing* (OpenTelemetry + Jaeger): seguir uma transferência da requisição HTTP até a notificação, passando pelo outbox e pelo RabbitMQ.~~ Feito.
4. **Qualidade e entrega**
   - ~~Testcontainers para testes de integração com PostgreSQL real.~~ Feito.
   - ~~CI no GitHub Actions (`./gradlew build`).~~ Feito.
   - ~~Dockerfile da aplicação.~~ Feito.
   - ~~Segurança com Spring Security + JWT:~~ Feito.
     - ~~Cadastro com senha e login.~~ Feito.
     - ~~Exigir o token nos endpoints e no Swagger.~~ Feito.
     - ~~Cada cliente só acessa o que é seu.~~ Feito.
   - ~~Verificação de vulnerabilidades conhecidas nas dependências, no CI.~~ Feito (OSV-Scanner sobre o `gradle.lockfile`).
5. **Migração para Java 25 + Spring Boot 4.2** (plano e registro em `docs/migration/`)
   - ~~Etapa 0: plano, ponto de partida e decisão registrada.~~ Feito.
   - ~~Etapa 1: Java 17 no Spring Boot 2.7.~~ Feito.
   - ~~Etapa 2: Spring Boot 3.5 (`jakarta.*`, Spring Security 6, Hibernate 6, Spring Batch 5).~~ Feito.
   - ~~Etapa 3: Spring Boot 4.2 + Java 25 (Spring Framework 7, Hibernate 7, Jackson 3, Gradle 9).~~ Feito.
   - ~~Etapa 4: fechamento (vulnerabilidades aceitas, regras do `CLAUDE.md`, monitoramento).~~ Feito.

## Débitos técnicos conhecidos

Itens identificados na análise do código. Resolver aos poucos, cada um em um commit próprio.

| # | Onde | Problema | Por que importa |
|---|---|---|---|
| 15 | Nomenclatura | Implementação do use case chamada `UseCaseAdapter` | Em hexagonal "adapter" costuma ser a borda; alternativa comum: `XxxService`/`XxxInteractor`. Decisão: manter o padrão atual por consistência até haver um refactor geral |
| 39 | E-mail ao cliente | O e-mail da recuperação sai numa fila em memória: se a aplicação cair antes de enviar, ele se perde (o cliente pede outro). O SMTP usa TLS só quando o servidor oferece, e o remetente não tem SPF/DKIM | Em produção: exigir TLS (`mail.smtp.starttls.required`), um provedor de e-mail com SPF e DKIM no domínio (senão a mensagem cai no spam) e, com mais tipos de e-mail, uma fila própria com novas tentativas, guardando só o que não é segredo (o código seria gerado na hora do envio) |
| 40 | Sessões | Um token de acesso roubado de uma sessão que continua vale até vencer (15 minutos): só o fim da sessão o recusa. Se o Redis falhar justamente ao gravar o fim de uma sessão, ela ainda entra por até 1 minuto. Não há tela das sessões abertas ("sair dos outros aparelhos" um por um) nem tolerância para a renovação repetida por falha de rede | Uma tela das sessões (aparelho, último uso) com a saída de cada uma, que já recusaria os tokens de acesso dela. Para a renovação repetida, aceitar o *refresh token* recém-usado por alguns segundos, devolvendo os mesmos tokens |
| 42 | Limite de tentativas de login | Quem sabe o e-mail de alguém ainda trava o login dele num aparelho novo (sem token de aparelho), ou quando o cliente não guarda o token. Cada login sem token cria uma linha em `trusted_devices` (um cliente que nunca guarda o token cria uma por login, por 90 dias), e não há tela dos aparelhos confiáveis. A janela do limite por endereço é fixa (até o dobro do limite na virada de uma janela) | Um CAPTCHA depois de algumas falhas do e-mail, para quem não tem aparelho; um limite de aparelhos por cliente (apagando os mais antigos); uma janela deslizante no script do Redis. Atrás de um *gateway*, o limite por endereço costuma ficar nele, e a aplicação precisa ler o endereço real com `server.forward-headers-strategy`, confiando só nos *proxies* conhecidos |
| 54 | Cache (Redis) | Os certificados locais são gerados à mão e trocados só rodando o script de novo. A chave do cache é uma só: trocá-la esvazia o cache e, com duas versões da API no ar ao mesmo tempo (no meio de um *deploy*), cada uma lê as cópias da outra como ausentes, e tudo vai ao banco até o *deploy* terminar. Quem tem a senha do Redis ainda pode regravar uma resposta "sessão ativa" de até 1 minuto atrás, dentro da validade dela | Em produção: certificados da autoridade da empresa ou do provedor de nuvem, renovados sozinhos, um Redis gerenciado na rede interna, e a chave num cofre de segredos (ex.: AWS KMS, Vault). Com muitas instâncias, aceitar duas chaves na leitura (a nova e a anterior, com um id da chave no valor) durante a troca |
| 62 | Porta de gestão (`/actuator/jobs`) | As senhas dos operadores passam sem TLS dentro da rede interna, as tentativas erradas não ficam no log e as contas só mudam depois de reiniciar a API | Em produção: TLS na porta de gestão (`management.server.ssl`, com o certificado gerenciado, e o Prometheus e o *healthcheck* confiando nele) ou um *proxy* com TLS na frente dela. Registrar as falhas de login dos operadores (o `AuthenticationFailureBadCredentialsEvent` do Spring Security). Com muitos operadores, um provedor de login (OIDC) no lugar do arquivo |

## Decisões de arquitetura (ADR resumido)

- **Migração para Java 25 + Spring Boot 4.2 (dezembro de 2026)**: o projeto nasceu em Java 8 + Spring Boot 2.7 de propósito, por ser comum em empresas com sistemas legados. A verificação de vulnerabilidades no CI mostrou o custo: 49 CVEs sem correção para Java 8, com correção só nas linhas que exigem Java 17+. A migração é feita em etapas (Java 17 no Boot 2.7, Boot 3.5, Boot 4.2 + Java 25), cada uma com o build verde e o seu capítulo em `docs/migration/`. Java 25 por ser o último LTS (suporte até 2033); Boot 4.2 por ter correções gratuitas até o fim de 2027. Concluída na etapa 4: nenhuma vulnerabilidade conhecida nas dependências, e o código usa os recursos do Java 25 descritos no `CLAUDE.md`.
- **`record` para o que só transporta valores, classe para o que tem regra**: Commands, DTOs, mensagens e o valor do cache são `record` (menos código, `equals` e `toString` de graça). Entidades e Value Objects continuam classes: o construtor de um `record` é sempre público, e eles precisam de construtor privado, fábricas com nome ou dois construtores. Como o `toString()` de um `record` mostra tudo, os que têm senha, token, CPF ou e-mail escrevem o próprio, e um teste (`SensitiveRecordToStringTest`) confere todos os records sozinho.
- **Beans registrados manualmente em `infrastructure/config`**: mantém `domain` e `application` livres de anotações Spring.
- **Uma interface por caso de uso**: favorece ISP e facilita mock nos testes do controller.
- **Policies como classes separadas**: cada regra é testável isoladamente e reutilizável entre use cases.
- **Entidade nasce completa**: o construtor de criação valida e marca `createdAt`; não há `create()`/`update()`/`delete()` públicos. **Factory só quando a criação tem lógica ou colaboradores** (ex.: `TransactionFactory`, que lê o saldo atual da conta); uma factory que só faria `new` é código sem função (YAGNI).
- **Value Objects no domínio** (ex.: `Money`): tipos imutáveis, comparados por valor, que validam a si mesmos ao nascer. Uma regra como "no máximo 2 casas" vive num lugar só, em vez de repetida em cada entidade, e não existe `Money` inválido. Ficam em `domain/shared` quando servem a mais de um módulo (`Money`) e no próprio módulo quando são só dele (`AccountNumber`, `Email`, `Document`).
- **Testes de integração em tarefa própria do Gradle** (`integrationTest`, separada por `@Tag`): `./gradlew test` continua rápido e sem Docker; `./gradlew build` e o CI rodam tudo.
- **Observabilidade com Micrometer, não com o agente de um fornecedor**: o código mede uma vez e o destino é trocado por dependência (`micrometer-registry-prometheus` hoje; Datadog ou New Relic seriam outro *registry*). Prometheus + Grafana rodam de graça no `docker-compose`, para quem clonar o projeto.
- **Alertas testados como código**: as regras ficam em `alerts.yml` e cada uma tem teste em `alerts-test.yml`, com valores de métrica inventados minuto a minuto (`promtool test rules`, no CI). Um alerta que nunca dispara é pior que nenhum, porque dá a impressão de que tudo está bem; sem teste, um erro na expressão só apareceria no dia do problema real.
- ***Watchdog* e *dead man's switch* para vigiar o próprio monitoramento**: um alerta não avisa que o Prometheus parou, porque quem dispara alertas é o próprio Prometheus. O `Watchdog` dispara sempre e passa pelo caminho inteiro; um serviço de fora espera esse sinal a cada minuto e avisa quando ele para. Precisa ser de fora: na mesma máquina, cairia junto. Localmente, um nginx que só registra o sinal faz o papel dele, como o Mailpit faz o do servidor de e-mail. O endereço do serviço real é segredo (quem o tiver pode mandar o sinal e esconder uma queda), por isso fica num arquivo.
- **Quem recebe o alerta é decidido no Alertmanager, pelo `severity`**: a regra no Prometheus só diz o que está errado e quão grave é; para quem vai, de quanto em quanto tempo e o que é silenciado ficam no Alertmanager. Cada receptor é um grupo de pessoas, avisado por e-mail (que fica como registro) e pelo Slack (onde a conversa sobre o problema acontece); trocar um canal, ou o plantão de pessoa, não mexe em nenhum alerta. Localmente, todo destino é um falso que guarda a mensagem na máquina (o Mailpit para os e-mails, um nginx no lugar do Slack e do *dead man's switch*), para quem clonar o projeto ver o alerta chegar sem configurar nada e sem conta em serviço nenhum. Os falsos se comportam como os reais no que importa: o Mailpit exige login, e o Alertmanager entra com a senha de um arquivo. Os segredos (senha do SMTP, endereços do Slack e do *dead man's switch*) ficam em arquivos ao lado do `alertmanager.yml`, nunca no YAML: em produção, só esses arquivos (vindos de um cofre de segredos, não do Git) e o servidor de e-mail mudam.
- ***Tracing* com o agente do OpenTelemetry, não com uma biblioteca**: o Spring Cloud Sleuth foi descontinuado e o sucessor (Micrometer Tracing) exige Spring Boot 3. O agente funciona em Java 8 e instrumenta HTTP, JDBC, JPA e RabbitMQ sem código; o destino é trocado por configuração (OTLP: Jaeger hoje, Tempo, Datadog ou Honeycomb amanhã). O código só usa a API do OpenTelemetry onde o agente não enxerga, o outbox, e só nos adaptadores. Sem o agente (nos testes, por exemplo), a API não faz nada.
- ***Tail sampling* num OpenTelemetry Collector, não amostragem no agente**: o agente decide no começo da operação (*head sampling*), quando ainda não sabe se ela vai falhar ou demorar; com 10%, perderia 9 de cada 10 erros. O Collector espera o *trace* terminar (30 s, o tempo de a notificação chegar pelo outbox) e guarda todos com erro ou lentos, mais uma amostra dos outros, nunca o ruído (a consulta do outbox a cada 5 s e os comandos soltos da subida, que eram quase todos os *traces*). A regra fica fora da aplicação: trocar o percentual ou o destino (Jaeger, Tempo, um fornecedor) não muda a imagem. O custo é um contêiner a mais, que guarda os *spans* na memória enquanto espera; com várias instâncias do Collector, os *spans* de um *trace* precisariam chegar ao mesmo (*load balancing* por `trace_id`).
- **Logs em JSON no container, texto no desenvolvimento**: o mesmo log, dois formatos (`LOG_FORMAT`). Em JSON cada valor é um campo, e ferramentas como Loki, Elasticsearch ou Datadog filtram sem interpretar texto. O `request_id` é aceito do cliente (ex.: um gateway) só se for curto e simples, para ninguém forjar linhas de log.
- **Gatilho dos jobs na porta de gestão, com um usuário de operação, sem perfil de administrador no token**: rodar um job à mão é tarefa de operação, não de cliente. Criar papéis no token só para isso exigiria administradores no domínio por um endpoint. A porta de gestão nunca sai da rede interna, mas só a rede deixaria qualquer um lá dentro (ou quem chegasse por um erro de configuração) rodar os jobs; por isso ele também exige a conta de um operador, com HTTP Basic (`OperatorSecurityConfig`). Uma conta por pessoa, não uma senha dividida: o log diz quem rodou cada job, e tirar o acesso de alguém é apagar a linha dele, sem trocar a senha dos outros. As contas ficam num arquivo no formato do `htpasswd` (o do Apache e do nginx), só com hashes BCrypt de custo 10 ou mais (`OperatorAccounts`); cada pessoa gera a própria linha digitando a senha, e quem instala o arquivo nunca a vê. Arquivo ausente, vazio, com senha em texto ou hash rápido impede a aplicação de subir. Um provedor de login (OIDC, como o Keycloak) seria o próximo passo com muitos operadores, ao custo de um serviço a mais. Saúde e métricas continuam abertas: só leem, e o Prometheus e o orquestrador precisam delas sem senha. O gatilho usa os mesmos *launchers* dos agendadores, então as garantias do Spring Batch (não repetir um dia terminado, continuar um dia que falhou) valem igual. A resposta não espera o fim (202 com o id da execução, consultado depois por `GET`): o rendimento de milhões de contas passaria do tempo limite de qualquer cliente HTTP, que veria um erro com o job ainda rodando.
- **Valores do cache cifrados com AES-GCM, com uma chave só e o id e a validade dentro do valor**: o TLS protege a rede e o ACL limita a senha da API, mas quem tivesse essa senha, ou uma cópia da memória do Redis (um *dump*, um *backup* do serviço gerenciado), leria os e-mails e CPFs. Cifrado, o Redis só guarda ruído; a chave fica fora dele, na configuração da API. O AES-GCM vem do próprio Java (`javax.crypto`), sem biblioteca nova, e também autentica: um valor alterado, ou escrito sem a chave, é recusado. Cifrar sozinho não basta contra quem escreve no Redis: ele poderia copiar o valor (válido, cifrado) de um cliente para a chave de outro, e a API mostraria os dados do primeiro ao segundo; ou regravar, sem validade, uma resposta "sessão ativa" de antes do logout. Por isso o valor cifrado leva o id a que pertence e a própria validade, e o decorador confere os dois. Uma chave só, sem versões: o cache é uma cópia, então trocar a chave só faz o banco responder até as cópias serem refeitas (no máximo 10 minutos), e um plano de troca com duas chaves só vale a pena com muitas instâncias (débito #54).
- **Redis com TLS e um usuário só da API**: o Redis guarda o e-mail e o CPF dos clientes do cache. Com TLS, quem vê a rede não lê nada, e a API confere o certificado (quem o assinou e o nome), para não entregar a senha a um Redis impostor. O usuário `default`, que pode tudo, fica desligado; a API entra com o `brazilbank`, que só alcança as chaves do cache e do limite e só os comandos que eles usam (`redis/redis.conf`). Uma senha vazada lê o cache (só o valor cifrado), mas não apaga (`FLUSHALL`), não lista (`KEYS`) e não reconfigura (`CONFIG`) o Redis, nem lê o que outro sistema guardar nele. As mesmas regras sobem nos testes de integração, que provam o que fica de fora (`RedisAccessIntegrationTest`). Os certificados locais vêm de um script com `openssl` (`redis/tls/generate-certs.sh`), que apaga a chave da autoridade no fim: ninguém assina outro certificado com ela. Os valores, além disso, vão cifrados (ver a decisão acima).
- **Saúde e métricas numa porta separada** (`management.server.port`): a porta pública nem tem as rotas `/actuator`, e a de gestão fica só na rede interna. O *readiness* depende do banco, mas não do RabbitMQ (as transferências seguem funcionando sem ele); o *liveness* não depende de nada externo, para uma queda do banco não reiniciar todas as instâncias.
- **Limpeza com *tasklet*, rendimento com *chunk***: o rendimento lê itens (contas) e processa cada um, então usa *chunk* (ler, escrever, gravar a posição). A limpeza não tem item para ler, só "apague o próximo lote": é uma *tasklet* repetida até devolver menos linhas que o limite. Nos dois casos, cada repetição é uma transação curta: apagar um milhão de linhas vira mil transações de mil, em vez de uma que trava a tabela por minutos.
- **Spring Batch como adaptador de entrada**: o job é mais um "controller", como o listener do RabbitMQ: o leitor e o escritor só chamam casos de uso (listar as contas que rendem, pagar o rendimento de uma conta). A regra fica no domínio, testável sem o Spring Batch; o Spring Batch cuida do que é dele: blocos, transação por bloco, histórico e reinício. As tabelas dele vêm de uma migration (V26), como o resto do schema.
- ***Circuit breaker* do cache com o Resilience4j, sem anotações**: com o Redis travado, cada leitura esperaria o *timeout* (200 ms) e gravaria um aviso no log. O *circuit breaker* conta as falhas das últimas 10 chamadas e, com metade falhando, para de tentar por alguns segundos; depois, uma chamada testa o Redis e, se ele responde, tudo volta ao normal. Só o módulo do *circuit breaker* entra, sem o *starter* do Spring (`@CircuitBreaker` e AOP): a chamada fica explícita no decorador, que já era o lugar onde a falha do cache é tratada, e é testada sem subir o Spring. Fica de fora o `resilience4j-micrometer`, que traria os outros módulos (*retry*, *bulkhead*...) por uma métrica só; a métrica (`brazilbank_cache_circuit_open`) é um `Gauge` do Micrometer.
- **Limite de login por endereço no Redis, sem Bucket4j**: a trava por e-mail não vê quem testa poucas senhas em muitos e-mails; o limite por endereço vê. Ele é contado no Redis, que já existe e é visto por todas as instâncias (contado na memória, cada instância daria o limite inteiro). A contagem é uma janela fixa, num *script* Lua de três linhas (`INCR`, e `PEXPIRE` na primeira requisição), atômico no Redis: uma chave por endereço, fácil de ler com o `redis-cli`. O Bucket4j daria um *token bucket*, mais suave na virada da janela, por uma dependência a mais e um formato que só ele lê. Sem o Redis, o limite deixa passar: recusar todos os logins porque o servidor de cache caiu seria pior, e a trava por e-mail, no banco, continua. Fica num *interceptor* do Spring MVC, não no caso de uso: o endereço é coisa do HTTP, e a recusa acontece antes de qualquer consulta ao banco.
- **Sessão com *refresh token* rotativo, não um token longo nem consulta a cada requisição**: um JWT não pode ser cancelado, então o de acesso ficou curto (15 minutos) e a sessão passou para um *refresh token* guardado no banco, que pode ser revogado (logout, troca de senha). A alternativa, recusar a cada requisição o token emitido antes da última troca de senha, cancelaria na hora, mas faria toda requisição consultar o estado do cliente e não permitiria sair de um aparelho só. O *refresh token* é opaco (256 bits aleatórios, não um JWT): só esta aplicação o lê, então não há o que assinar. O banco guarda o SHA-256, não o BCrypt: o segredo não pode ser adivinhado, e o hash sem sal deixa encontrá-lo pelo valor. A rotação com detecção de reuso (OAuth 2.0 Security BCP) transforma o roubo de um *refresh token* em algo que se denuncia sozinho, e a duração da sessão contada do login impede um token roubado de viver para sempre.
- **Token de acesso recusado pela sessão, com o banco como verdade e o Redis como cache**: depois de encerrar a sessão, os 15 minutos do token de acesso ainda deixavam o ladrão entrar. O token passou a levar o id da sessão (`sid`), e cada requisição pergunta se ela foi encerrada. A pergunta é sobre a sessão, não sobre cada token (`jti`): a saída só conhece o *refresh token*. A resposta vem do banco, que já guardava o fim da sessão, e fica 1 minuto no Redis. Guardar só uma lista de sessões encerradas no Redis seria mais simples, mas ele não grava em disco e descarta chaves quando enche: uma sessão encerrada sumiria da lista e voltaria a valer, sem nenhum erro que mandasse a pergunta ao banco. Como cache, uma chave perdida só custa uma consulta. Com o Redis fora, todas as perguntas vão ao banco (uma consulta por requisição, pelo índice): recusar todos os tokens derrubaria a API junto com o Redis, e aceitar todos desfaria cada logout. Sobra um token roubado de uma sessão que continua, até vencer (débito #40).
- **Aparelho confiável contra a trava de propósito, não trava por e-mail + endereço nem CAPTCHA**: a trava por e-mail é o que impede chutar a senha de alguém de muitos lugares, mas também deixa qualquer um, sabendo o e-mail, tirar o cliente do ar. Travar o par e-mail + endereço resolveria a trava de propósito, mas daria 5 chutes por endereço a quem tem muitos (uma *botnet*). O CAPTCHA precisaria de uma tela, que este projeto não tem. O aparelho confiável (os *device cookies* da OWASP) separa as duas coisas: quem já entrou num aparelho com a senha certa ganha uma contagem só daquele aparelho, e todos os outros continuam dividindo a trava do e-mail. O token é opaco e guardado só com o SHA-256, como o *refresh token* (a porta `TokenSecrets` serve aos dois), e a regra da contagem fica num lugar só (`LoginFailures`), usada pelo e-mail e pelo aparelho. Sobra a trava num aparelho novo (débito #42).
- **Recuperação de senha com código por e-mail, enviado noutra *thread*, não pelo outbox**: o código prova que a pessoa lê o e-mail do cliente. É curto para ser digitado (8 dígitos), por isso a segurança vem de três limites juntos (15 minutos, 5 tentativas, um código novo por minuto) e do hash lento no banco. Um *link* com um segredo longo seria a alternativa, mas exigiria uma página web, que este projeto não tem. O e-mail sai depois da resposta, numa fila em memória limitada (`MailConfig`): esperar pelo servidor de e-mail, que só é chamado para clientes, faria o tempo da resposta revelar quem é cliente. O outbox, usado para os eventos, guardaria o código em texto no banco até o envio; perder um e-mail numa queda só faz o cliente pedir outro (débito #39). A recuperação não pede o token: é justamente para quem não consegue entrar.
- **Cache como decorador da porta, não `@Cacheable` no caso de uso**: o `CachingCustomerRepository` implementa a mesma interface do repositório do banco e o embrulha; quem pede um `CustomerRepository` recebe os dois sem saber. O domínio e a aplicação continuam sem Spring, o que vai ao cache fica num lugar só, e a falha do Redis é tratada ali, explicitamente. O código usa a interface `Cache` do Spring, não o Redis direto: nos testes unitários, um cache em memória faz o papel dele. Os valores vão em JSON (`CachedCustomer`), não com a serialização do Java, que exigiria `Serializable` no domínio e quebraria a cada mudança na classe.
- **Extrato e notificações por cursor, não por número de página**: com *offset*, cada página paga por todas as anteriores (o banco lê e descarta as linhas puladas) e o total exige contar o histórico inteiro a cada requisição. O cursor custa o mesmo em qualquer página e não repete linhas quando chega uma transação nova. Perde-se o total e o salto para a página N, que um extrato (lido do mais novo para trás, como um *feed*) não precisa. As notificações seguem o mesmo caminho, pelo mesmo motivo. Listas pequenas (as contas de um cliente, no máximo 3 abertas) continuam com número de página, que é mais simples para quem chama.
- **Vulnerabilidades das dependências com OSV-Scanner sobre o `gradle.lockfile`, não com Dependabot nem OWASP Dependency-Check**: o *lock* do Gradle grava a versão exata de cada biblioteca, inclusive as que vêm junto com outras e as escolhidas pelo BOM do Spring Boot, que não aparecem no `build.gradle`. O OSV-Scanner procura essa lista numa base pública (que reúne os alertas do GitHub e dos próprios projetos), sem chave de API, em segundos, e falha o build. O Dependabot não enxerga as versões do BOM sem um passo extra e só avisa, sem falhar nada; o OWASP Dependency-Check precisa de uma chave da NVD e baixa uma base de centenas de MB. As vulnerabilidades sem correção ficam no `osv-scanner.toml`, cada uma com o motivo, para a decisão ficar registrada e revisada no *code review*; uma nova, que não está lá, falha o build. Uma vez por semana o CI roda só essa verificação, porque alertas novos aparecem sem o código mudar.
- **`open-in-view` desligado**: ligado (o padrão do Spring Boot), cada requisição segura a conexão do banco da primeira consulta até a resposta, inclusive durante o hash da senha no cadastro, que é lento de propósito. Com um *pool* de 10 conexões, isso faria as outras requisições esperarem. Ele só serve para ler relacionamentos *lazy* fora da transação, e aqui não há nenhum: as entidades JPA viram domínio dentro do adapter e se referem a outros agregados por id. O `DatabaseConnectionIntegrationTest` mede as conexões em uso durante o hash.
- **Referência entre agregados por id**: `Account` guarda só o `customerId` (`UUID`), nunca o objeto `Customer`; na entidade JPA também não há `@ManyToOne`. A integridade fica com a chave estrangeira do banco. Isso mantém cada agregado carregável e gravável sozinho, sem *lazy loading* nem consultas extras escondidas.
