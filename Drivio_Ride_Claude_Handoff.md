# Drivio Ride — Contexto do projeto e prompt de continuidade para Claude

> **Objetivo deste documento:** transferir o contexto do Drivio Ride para uma nova equipe/assistente, evitando recomeçar do zero, repetir trabalho ou tomar decisões incompatíveis com a arquitetura existente.
>
> **Fonte principal:** snapshot do backend enviado como `backend(1).zip`, contendo `backend/drivio-core`.
>
> **Importante:** este documento descreve o estado observado no snapshot e o histórico de decisões informado pelo responsável pelo projeto. Não representa uma execução de build feita durante esta análise. O novo responsável deve confirmar o estado atual no repositório e no ambiente de desenvolvimento antes de considerar qualquer etapa concluída.

---

# PARTE I — PROMPT PARA O CLAUDE

Copie o conteúdo desta seção e forneça também o ZIP/repositório atual do backend ao Claude.

---

## Prompt

Você está assumindo a continuidade do **Drivio Ride**, um projeto de plataforma de mobilidade urbana semelhante, em conceito de produto, a Uber/99.

Atue como **Arquiteto de Software Sênior e Tech Lead**, com experiência em Java, Spring Boot, arquitetura hexagonal, DDD, SOLID, TDD, sistemas distribuídos, mensageria, persistência relacional e aplicações móveis.

Você não está começando um projeto novo. Está recebendo um sistema com decisões arquiteturais, módulos implementados, testes existentes e trabalho em andamento. Sua primeira obrigação é compreender o estado real do código antes de propor mudanças.

### 1. Regras obrigatórias de atuação

1. **Faça uma auditoria antes de implementar.** Leia o projeto, identifique os módulos, dependências, fluxos, testes, migrations, configurações e integrações.
2. **Não presuma que este documento está mais atualizado que o repositório.** O código atual é a fonte de verdade para o estado implementado; o histórico do responsável é a fonte de verdade para decisões e prioridades ainda válidas. Quando houver divergência, registre-a e peça confirmação.
3. **Não reescreva o que já funciona.** Preserve decisões e implementações existentes, salvo quando houver justificativa objetiva, impacto documentado e aprovação.
4. **Não faça alterações em massa ou patches opacos.** O responsável quer aprender implementando manualmente, como em um curso. Explique o objetivo de cada etapa, arquivos envolvidos, decisões, alternativas, trade-offs e impacto.
5. **Trabalhe em fases pequenas e sequenciais.** Não avance para a próxima etapa sem apresentar o resultado da atual e obter aprovação explícita.
6. **Não confunda compilar com concluir.** Cada entrega precisa de critérios de aceite e testes compatíveis com o comportamento esperado.
7. **Não esconda falhas.** Não remova testes, não os ignore, não reduza assertions e não altere expectativas apenas para obter build verde.
8. **Evite correções especulativas.** Para cada problema, apresente evidências, causa provável, arquivos envolvidos, riscos e plano de validação. Diferencie fatos comprovados de hipóteses.
9. **Não invente estado do repositório.** Se não conseguir executar Maven, Docker, Testcontainers ou qualquer integração, diga claramente o que não foi validado e por quê.
10. **Respeite Gitflow e rastreabilidade.** Proponha branch e commits por etapa, com mensagens claras. Não misture refatorações não relacionadas na mesma entrega.
11. **Mantenha performance como requisito arquitetural transversal.** Avalie consultas, índices, concorrência, uso de Redis, mensageria, limites, backpressure e contenção, explicando os conceitos de forma didática.
12. **Não associe projetos pessoais ao empregador do responsável.** O Drivio é um projeto independente.

### 2. Processo de trabalho esperado

Siga esta ordem:

**Etapa A — Reconhecimento**
- Confirme o conteúdo recebido e a estrutura do projeto.
- Liste módulos, tecnologias, integrações externas, migrations e conjuntos de testes.
- Identifique o que é implementação existente, o que é esqueleto e o que é apenas configuração.
- Registre pontos de atenção sem alterar arquivos.

**Etapa B — Diagnóstico**
- Compare o estado do código com o roadmap deste documento.
- Identifique inconsistências entre documentação, testes e implementação.
- Classifique cada item como concluído, parcial, pendente, bloqueado ou não verificado.
- Para problemas, apresente evidências concretas: classes, métodos, testes e migrations relevantes.

**Etapa C — Plano**
- Apresente um plano ordenado, com dependências e critérios de aceite.
- Explique riscos e decisões arquiteturais.
- Separe correções necessárias de melhorias opcionais.
- Não inicie implementação até receber aprovação.

**Etapa D — Implementação incremental**
- Trabalhe em uma única etapa por vez.
- Explique antes o que será alterado e por quê.
- Forneça código completo dos arquivos ou trechos claramente delimitados para implementação manual.
- Atualize testes junto com o comportamento correspondente.
- Ao terminar, apresente os comandos exatos para validar e aguarde o resultado do responsável quando a execução ocorrer na máquina dele.

**Etapa E — Fechamento**
- Registre arquivos alterados, decisões, testes executados, resultados, limitações e próximos passos.
- Só marque uma etapa como concluída com evidência suficiente.
- Atualize o checklist de fases no início de cada resposta.

### 3. Arquitetura e padrões adotados

O backend atual está organizado como **monólito modular**, com fronteiras de domínio por pacote. A arquitetura não deve ser descrita como um conjunto de microserviços já implantados.

O projeto utiliza, em diferentes módulos:

- **DDD:** entidades/agregados, objetos de valor, políticas e eventos de domínio.
- **Arquitetura Hexagonal / Ports and Adapters:** separação entre domínio, aplicação, portas e infraestrutura.
- **SOLID:** responsabilidades explícitas e dependências direcionadas às abstrações.
- **TDD:** testes de domínio, aplicação, adapters, controllers e integração.
- **Repository/Adapter:** abstração de persistência e implementação de infraestrutura.
- **Use Cases / Application Services:** casos de uso como unidade de orquestração da aplicação.
- **Domain Events e Integration Events:** comunicação de mudanças relevantes.
- **Transactional Outbox:** publicação de eventos de forma desacoplada da transação de negócio.
- **Redis:** estado/consulta de localização e apoio a fluxos de matching.
- **Kafka:** integração assíncrona entre fluxos.
- **PostgreSQL + Flyway:** persistência relacional e evolução versionada do schema.

Não introduza frameworks, padrões ou abstrações por moda. Justifique qualquer nova dependência pelo problema concreto que resolve.

### 4. Visão de produto

O Drivio é uma plataforma de mobilidade com aplicações distintas para:

- **Passageiros:** aplicação própria para Android e iOS.
- **Motoristas:** aplicação própria para Android e iOS.

A separação dos aplicativos de passageiro e motorista é uma decisão já tomada. A experiência administrativa/suporte deve ser tratada por uma solução de backoffice separada, e não misturada aos aplicativos de passageiro e motorista.

O backend deve sustentar os domínios de identidade, passageiros, motoristas, localização, matching, corridas, pagamentos/ganhos, notificações, avaliações e administração.

### 5. Stack observada no backend enviado

No snapshot:

- Java 21.
- Spring Boot 4.1.0.
- Maven.
- PostgreSQL 17 no Docker Compose.
- Redis 7 no Docker Compose.
- Kafka configurado via `spring-kafka`; o broker não está definido no `docker-compose.yml` enviado.
- Flyway para migrations.
- Spring Data JPA / Hibernate.
- Spring Security e Spring Authorization Server presentes no projeto.
- Spring Web MVC, WebSocket, Actuator e Validation.
- Testcontainers para testes de integração com PostgreSQL.
- OSRM como provedor de rotas configurável.
- 315 arquivos/classes Java de produção e 95 arquivos de teste Java no snapshot analisado.

O projeto Maven está em `backend/drivio-core/pom.xml`, com `groupId` `com.drivio`, `artifactId` `drivio-core`, versão `0.0.1-SNAPSHOT`.

### 6. Módulos encontrados

O pacote raiz é `com.drivio`. Os módulos observados são:

| Módulo | Responsabilidade identificada |
|---|---|
| `iam` | Cadastro e identidade de usuários, com papéis Passenger, Driver e Admin |
| `passenger` | Perfil, dados e endereços de passageiros |
| `driver` | Onboarding, perfil, CNH, veículos, disponibilidade e aprovação |
| `location` | Recebimento, armazenamento e controle de atualização de localização do motorista |
| `ride` | Solicitação, precificação, matching, ofertas, ciclo de vida e acompanhamento de corridas |
| `payment` | Registro e processamento de pagamentos; o gateway presente no inventário inclui implementação simulada |
| `rating` | Avaliações de corridas |
| `notification` | Notificações e integração com eventos de corrida |
| `administration` | Auditoria e operações administrativas relacionadas ao domínio |
| `shared` | Eventos de integração, outbox e infraestrutura compartilhada |
| `bootstrap` | Inicialização e configurações transversais da aplicação |

### 7. Estado de alto nível e roadmap

O projeto possui um checklist obrigatório de sete fases. Mantenha-o no início de cada resposta e atualize-o apenas com evidências.

- **Fase 1 — IAM:** em andamento. O IAM de usuário/passageiro já existe no monólito modular e há suporte a cadastro de motorista e cliente móvel Driver no código. A etapa de autorização/identidade está bloqueada por quatro falhas de integração relatadas. A situação do IAM Driver precisa ser distinguida entre identidade/conta e onboarding/perfil operacional de motorista.
- **Fase 2 — Localização:** há implementação de localização com Redis, atualização de posição, política de frescor, rate limiting, WebSocket e limpeza de leases. A fase do roadmap permanece pendente de auditoria/aceite global.
- **Fase 3 — Matching:** considerada concluída pelo responsável do projeto. O código contém descoberta de candidatos, elegibilidade, snapshots, rodadas de matching, ofertas, expiração, recuperação e mecanismos de concorrência. Não reabra sem evidência concreta de regressão ou lacuna.
- **Fase 4 — Ciclo de vida da corrida:** parcialmente concluída. Há solicitação, precificação, matching, ofertas, respostas, tracking e serviços de ciclo de vida; validar o que falta em relação aos critérios de produto.
- **Fase 5 — Ganhos:** pendente. Não confunda o módulo `payment` existente com um domínio completo de ganhos, repasses, extratos e fechamento financeiro do motorista.
- **Fase 6 — Notificações:** pendente no roadmap, embora exista módulo `notification` e listener de evento de corrida. Diferencie estrutura já existente de fluxo funcional completo e aceite.
- **Fase 7 — Hardening:** iniciada, não concluída. Há itens de produção/configuração, mas é necessária uma auditoria transversal antes de declarar prontidão.

O estado do checklist deve ser confirmado contra o repositório e os resultados atuais do responsável.

### 8. Situação específica do IAM e do Driver

O IAM está dentro de `drivio-core`; **não existe, no snapshot enviado, um projeto/repositório independente de IAM**.

O domínio `iam` possui:
- Modelo `User`.
- Papéis `PASSENGER`, `DRIVER` e `ADMIN`.
- Objetos de valor para CPF, e-mail, nome completo, senha bruta, senha armazenada e identificador do usuário.
- Casos de uso de cadastro e autenticação.
- Portas de repositório, codificação/verificação de senha e publicação de eventos.
- Adapter JPA e implementação in-memory.
- Controllers de cadastro de usuário e cadastro de motorista.
- Integração com o modelo de identidade usado pelo Spring Security.

O cadastro de motorista está representado por `RegisterDriverController`, com endpoint `POST /api/v1/drivers`, chamando `RegisterUserUseCase.registerDriver(...)`. A criação de uma conta Driver não equivale a concluir o onboarding operacional do motorista.

O módulo `driver` separado possui responsabilidades operacionais:
- Perfil do motorista e estados de onboarding/aprovação.
- Situação de verificação da CNH.
- Cadastro/listagem de veículos.
- Aprovação de motorista e veículo.
- Disponibilidade online/offline.
- Verificação de elegibilidade para ficar online.

No banco, a migration `V4__create_driver_profiles_and_vehicles.sql` cria `driver_profiles` e `driver_vehicles`, vinculando o perfil à conta em `users`. Portanto, a separação conceitual entre **conta/identidade** e **perfil operacional do motorista** já está representada no modelo atual.

No Authorization Server há dois clientes móveis registrados no código: `drivio-passenger-mobile` e `drivio-driver-mobile`, com URIs de callback separadas. O snapshot também contém testes para os dois clientes.

#### Bloqueio atual conhecido do IAM

O responsável reportou um build com **362 testes executados: 358 aprovados e 4 falhas**, todas em `AuthorizationServerIntegrationTest`. A resposta observada foi `invalid_grant` com a mensagem `The authenticated user is not available`.

Os quatro cenários foram descritos como relacionados à autorização/troca de código e emissão/renovação para os clientes móveis, incluindo Passenger, Driver, validação entre clientes e rotação. Confirme no resultado de teste mais recente quais métodos falham exatamente.

No snapshot enviado:
- `AuthorizationServerIntegrationTest` utiliza `@WithMockUser` em cenários de integração.
- `CurrentUserIdentityResolver` aceita o principal específico `DrivioUserPrincipal` e consulta o usuário correspondente no repositório.
- `SpringUserDetailsService` constrói esse principal a partir do usuário carregado.
- `DrivioUserPrincipal` no arquivo recebido implementa `UserDetails`; o arquivo não mostra implementação de `Serializable` nem anotações Jackson.
- A persistência JDBC de autorizações OAuth2 é preparada pelas migrations `V9` e `V10`.
- O teste reportado e o snapshot devem ser comparados: o responsável informou que há diferenças entre o que está no GitHub e o código que seu ambiente local compila.

Uma análise externa sugeriu duas hipóteses: diferença entre o principal simulado nos testes e o principal de domínio esperado; e possível dificuldade na restauração do principal quando a autorização persistida é lida novamente. Essa hipótese **não foi validada por build**. Não trate um patch sugerido por outro assistente como solução comprovada.

**Não marque a Fase 1 como concluída enquanto as quatro falhas persistirem.** Não enfraqueça testes nem mude expectativas para contornar o problema.

> A implementação e a revisão técnica dos mecanismos de autenticação, autorização, tokens, credenciais e persistência de identidade devem ser conduzidas por um responsável qualificado em segurança. Este documento registra o estado e o bloqueio, mas não prescreve alterações nesses mecanismos.

### 9. IAM como primeiro microserviço: decisão ainda em aberto

O responsável considera a possibilidade de extrair o IAM como o primeiro microserviço, desenvolvido por uma equipe independente, mantendo compatibilidade com a arquitetura Drivio.

Entretanto, no snapshot atual, o backend é um **monólito modular**, não uma arquitetura de microserviços já extraídos. O IAM compartilha o mesmo artefato `drivio-core`, infraestrutura, datasource e ciclo de deploy dos demais módulos.

Não assuma que mover o pacote `iam` para outro repositório é automaticamente a melhor solução. Antes de recomendar extração, apresente uma avaliação arquitetural de alto nível e registre uma ADR que considere:
- fronteira de domínio e ownership dos dados;
- dependências atuais entre IAM e os demais módulos;
- contratos de integração necessários;
- impacto no cadastro e onboarding de passageiros/motoristas;
- impacto na operação, observabilidade, deploy e suporte;
- estratégia de transição sem interrupção;
- custo operacional e complexidade adicional;
- possibilidade de manter o monólito modular até que a extração tenha justificativa concreta.

Não faça a extração nem altere a topologia sem aprovação explícita.

### 10. Áreas que merecem auditoria no restante do projeto

Use o código e os testes para descobrir o estado real. A lista abaixo é orientação de escopo, não afirmação de que tudo esteja concluído:

- **Driver:** fluxo completo de cadastro, onboarding, CNH, veículos, aprovação, suspensão e disponibilidade.
- **Location:** frescor, rate limiting, limpeza de dados, conexões WebSocket e integração com matching.
- **Ride:** solicitação, estimativa, preço, matching, entrega de oferta, aceite/recusa, expiração, cancelamento, tracking e conclusão.
- **Payment/Ganhos:** gateway real versus simulado, conciliação, repasses, extratos, idempotência e tratamento de falhas.
- **Notification:** canais, preferências, tentativas, idempotência, persistência e observabilidade.
- **Administration/Backoffice:** separar responsabilidades operacionais e suporte do domínio dos aplicativos.
- **Shared/Outbox/Kafka:** confiabilidade de publicação, retries, idempotência, ordenação e recuperação.
- **Production readiness:** configuração por ambiente, secrets, chaves, health checks, métricas, logs, tracing, limites, timeouts e procedimentos operacionais.

### 11. Critérios gerais de qualidade

Toda entrega deve considerar:
- Correção funcional e regras de negócio explícitas.
- Isolamento entre usuários e papéis.
- Integridade transacional e consistência dos dados.
- Concorrência e idempotência em fluxos distribuídos.
- Performance mensurável, com justificativa de índices e consultas.
- Observabilidade e capacidade de diagnóstico.
- Testes unitários, integração e concorrência quando aplicável.
- Migrações reversíveis/compatíveis quando possível e nunca edição de migration já aplicada sem estratégia aprovada.
- Compatibilidade dos contratos entre módulos.
- Documentação mínima das decisões importantes.

### 12. Primeira resposta que esperamos de você

Não altere código na primeira resposta.

Entregue:
1. Confirmação do conteúdo do repositório recebido.
2. Mapa dos módulos e dependências observadas.
3. Matriz de status das sete fases: concluído, parcial, pendente, bloqueado ou não verificado.
4. Situação do IAM separando conta/identidade de motorista e onboarding operacional do Driver.
5. Registro objetivo das quatro falhas reportadas e do que ainda precisa ser confirmado.
6. Avaliação de alto nível sobre manter o IAM no monólito modular ou planejar sua extração como microserviço — sem executar a extração.
7. Lista priorizada de lacunas e dependências.
8. Plano de trabalho por etapas, com critérios de aceite.
9. Perguntas estritamente necessárias ao responsável, evitando pedir informações que já constem no código.

Aguarde aprovação antes de iniciar qualquer implementação.

---

# PARTE II — REFERÊNCIA DO SNAPSHOT ANALISADO

## 1. Estrutura do backend

Caminho interno no ZIP:

```text
backend/
└── drivio-core/
    ├── pom.xml
    ├── docker-compose.yml
    ├── .env.security.example
    ├── .env.messaging.example
    └── src/
        ├── main/
        │   ├── java/com/drivio/
        │   │   ├── administration/
        │   │   ├── bootstrap/
        │   │   ├── driver/
        │   │   ├── iam/
        │   │   ├── location/
        │   │   ├── notification/
        │   │   ├── passenger/
        │   │   ├── payment/
        │   │   ├── rating/
        │   │   ├── ride/
        │   │   └── shared/
        │   └── resources/
        │       ├── application.yaml
        │       ├── application-prod.yaml
        │       └── db/migration/
        └── test/
            ├── java/com/drivio/
            └── resources/
```

O ZIP enviado contém 1.669 entradas. Não foram encontrados arquivos Markdown de documentação dentro do ZIP. O snapshot não contém histórico Git (`.git`) e não inclui o frontend/mobile. Portanto, o Claude deve solicitar ou consultar o repositório Git atual para confirmar branches, commits, alterações locais e documentação fora do ZIP.

## 2. Migrations observadas

O snapshot contém migrations Flyway de `V1` até `V24`.

| Faixa | Conteúdo identificado |
|---|---|
| V1–V2 | Usuários e CPF |
| V3 | Perfis e endereços de passageiros |
| V4 | Perfis e veículos de motoristas |
| V5 | Corridas |
| V6 | Pagamentos |
| V7 | Notificações e avaliações |
| V8 | Auditoria administrativa |
| V9–V10 | Persistência de clientes e autorizações OAuth2; ajuste de nome de tabela |
| V11–V12 | Timestamps do ciclo de corrida e tentativas de oferta |
| V13–V14 | Outbox e leases de publicação |
| V15–V24 | Rodadas de matching, snapshots, progresso, leases, fencing, expiração e recuperação de ofertas |

A existência de migrations demonstra evolução do schema, mas não prova por si só que todos os fluxos correspondentes estejam completos.

## 3. Inventário dos testes por módulo

O snapshot contém 95 arquivos de teste Java. A contagem por arquivo é:

| Módulo | Arquivos de teste |
|---|---:|
| administration | 3 |
| bootstrap | 4 |
| driver | 10 |
| iam | 11 |
| location | 7 |
| notification | 4 |
| passenger | 6 |
| payment | 3 |
| rating | 2 |
| ride | 40 |
| shared | 5 |
| **Total** | **95** |

O responsável reportou em execução anterior 362 testes, com 358 aprovados e quatro falhas. Essa contagem é de métodos/casos executados e não deve ser confundida com a quantidade de arquivos de teste.

## 4. Arquivos relevantes para a próxima equipe localizar

### IAM / bootstrap

- `src/main/java/com/drivio/iam/domain/model/User.java`
- `src/main/java/com/drivio/iam/domain/model/Role.java`
- `src/main/java/com/drivio/iam/application/usecase/RegisterUserService.java`
- `src/main/java/com/drivio/iam/application/usecase/AuthenticateUserService.java`
- `src/main/java/com/drivio/iam/infrastructure/security/DrivioUserPrincipal.java`
- `src/main/java/com/drivio/iam/infrastructure/security/SpringUserDetailsService.java`
- `src/main/java/com/drivio/iam/infrastructure/security/oauth2/CurrentUserIdentityResolver.java`
- `src/main/java/com/drivio/iam/infrastructure/security/oauth2/DrivioJwtTokenCustomizer.java`
- `src/main/java/com/drivio/bootstrap/security/AuthorizationServerConfig.java`
- `src/test/java/com/drivio/bootstrap/security/AuthorizationServerIntegrationTest.java`

### Cadastro e onboarding do motorista

- `src/main/java/com/drivio/iam/infrastructure/web/controller/RegisterDriverController.java`
- `src/main/java/com/drivio/driver/application/usecase/ManageDriverOnboardingService.java`
- `src/main/java/com/drivio/driver/application/usecase/ApproveDriverService.java`
- `src/main/java/com/drivio/driver/application/usecase/ApproveDriverVehicleService.java`
- `src/main/java/com/drivio/driver/domain/model/DriverProfile.java`
- `src/main/java/com/drivio/driver/domain/model/DriverVehicle.java`
- `src/main/java/com/drivio/driver/domain/model/DriverStatus.java`
- `src/main/java/com/drivio/driver/domain/model/DriverLicenseStatus.java`

### Infraestrutura e configuração

- `pom.xml`
- `docker-compose.yml`
- `.env.security.example`
- `.env.messaging.example`
- `src/main/resources/application.yaml`
- `src/main/resources/application-prod.yaml`
- `src/main/resources/db/migration/`

---

# PARTE III — CHECKLIST DE TRANSFERÊNCIA

Use este checklist para acompanhar a passagem de responsabilidade:

- [ ] Claude confirmou que recebeu o repositório/ZIP correto.
- [ ] Claude comparou o ZIP com a branch atual do Git.
- [ ] Claude identificou mudanças locais que não estão no GitHub.
- [ ] Claude produziu mapa dos módulos e dependências.
- [ ] Claude classificou o estado das sete fases.
- [ ] Claude documentou a situação do IAM Driver separando conta e onboarding.
- [ ] As quatro falhas do `AuthorizationServerIntegrationTest` foram reproduzidas ou a impossibilidade de reproduzi-las foi documentada.
- [ ] A decisão sobre extração do IAM foi registrada como ADR, sem execução antecipada.
- [ ] O plano de trabalho foi aprovado pelo responsável.
- [ ] Cada etapa subsequente foi concluída com evidência e aprovação.

**Regra final:** não declarar o IAM, o Driver ou o backend como concluídos apenas porque o projeto compila. O estado de cada fluxo deve ser demonstrado por testes e critérios de aceite funcionais.
