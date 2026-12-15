# Sistema Odontológico

Aplicação web para consultórios odontológicos. Cada dentista tem seu consultório e sua agenda, e os pacientes agendam avaliações no consultório em que se cadastraram.

## Funcionalidades

- **Cadastro e login** de pacientes e dentistas, com JWT e limite de tentativas contra força bruta.
- **Consultórios por cidade**: o dentista cria o consultório no cadastro, e o paciente escolhe um consultório da sua cidade.
- **Convite de dentistas**: um link de uso único coloca outro dentista no mesmo consultório.
- **Agendamento pelo paciente**: o paciente vê os dias e horários livres e marca uma avaliação.
- **Agenda semanal do dentista**: mostra os horários livres e ocupados, permite marcar qualquer procedimento e cancelar consultas.
- **Catálogo de procedimentos** com a duração de cada um, editável em um arquivo YAML sem mexer no código.

## Tecnologias

| Camada | Stack |
|---|---|
| Backend | Java 17, Spring Boot 3.5, Spring Security (OAuth2 Resource Server / JWT HS256), Spring Data JPA, Maven |
| Frontend | Angular 22, TypeScript, Vitest |
| Banco | PostgreSQL hospedado no [Supabase](https://supabase.com) |

## Estrutura do projeto

```
├── src/main/java/com/sistema/odontologico/
│   ├── autenticacao/   login, JWT, /api/auth
│   ├── cadastro/       cadastro de pacientes e dentistas
│   ├── config/         segurança, rate limit, limpeza de esquema legado
│   ├── consulta/       agendamento, agenda e procedimentos
│   ├── consultorio/    consultórios e cidades
│   ├── convite/        convites de dentista
│   ├── dentista/       perfil de dentista
│   └── paciente/       perfil de paciente
├── src/main/resources/application.properties   configuração (agenda, cidades, segurança)
├── procedimentos.yml   catálogo de procedimentos e durações (obrigatório)
├── docs/seguranca-rls.sql   script de segurança do Supabase
├── frontend/           aplicação Angular
└── .env.example        modelo das variáveis de ambiente
```

## Como rodar

### Pré-requisitos

- JDK 17
- Node.js LTS
- Uma conta no Supabase

### 1. Criar o banco no Supabase

1. Crie um projeto no Supabase e anote a senha do banco que você definir na criação.
2. Clique em **Connect** e escolha **Session pooler**.
3. Anote o host (`aws-0-<regiao>.pooler.supabase.com`), a porta `5432`, o banco `postgres` e o usuário `postgres.<ref>`.

### 2. Configurar o `.env`

Crie o `.env` na raiz a partir do modelo:

```bash
cp .env.example .env
```

| Variável | Descrição |
|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD` | Dados do Session pooler do passo 1 |
| `JWT_SECRET` | Segredo de assinatura dos tokens, com **no mínimo 32 caracteres aleatórios** |
| `JPA_SHOW_SQL` | Opcional. Use `true` para registrar o SQL gerado pelo Hibernate |

O `.env` está no `.gitignore` e **nunca deve ser versionado**. Variáveis de ambiente do sistema têm prioridade sobre ele.

Para gerar um `JWT_SECRET`:

```bash
openssl rand -base64 48
```

### 3. Subir o backend

Na raiz do projeto (o backend precisa ser iniciado dessa pasta, porque lê o `.env` e o `procedimentos.yml` de lá):

```bash
./mvnw spring-boot:run      # Linux/macOS/Git Bash
mvnw.cmd spring-boot:run    # Windows (cmd/PowerShell)
```

A API sobe em http://localhost:8080. Na primeira execução, o Hibernate (`ddl-auto=update`) cria as tabelas.

### 4. Proteger o banco (uma vez por banco)

Depois que as tabelas forem criadas, abra o **SQL Editor** do Supabase e rode o [`docs/seguranca-rls.sql`](docs/seguranca-rls.sql).

Todo projeto Supabase expõe as tabelas do schema `public` em uma API REST pública, acessível com a chave `anon`, que é pública. Este sistema não usa essa API: o backend conecta direto no Postgres. O script liga o RLS sem policies e revoga os privilégios dos papéis `anon` e `authenticated`, o que fecha essa porta sem afetar o backend. Ele pode ser rodado mais de uma vez sem problema.

Para conferir, o `SELECT` no começo do script deve mostrar `rowsecurity = true` em todas as tabelas. Ao criar uma tabela nova, acrescente o `ENABLE ROW LEVEL SECURITY` dela no script.

### 5. Subir o frontend

```bash
cd frontend
npm install
npm start
```

Acesse http://localhost:4200. O `proxy.conf.json` encaminha as chamadas de `/api` para `localhost:8080`.

## Configuração

### Cidades

As cidades aceitas no cadastro ficam em `application.properties`, separadas por vírgula:

```properties
app.cidades=Pouso Alegre,Outra Cidade
```

Também dá para definir a lista pela variável de ambiente `APP_CIDADES`. No `.env` o nome `APP_CIDADES` **não** funciona: lá, use a chave `app.cidades`. O servidor recusa o cadastro em cidades que não estejam na lista.

### Agenda

Ajustada em `application.properties`:

| Propriedade | Padrão | Descrição |
|---|---|---|
| `app.agenda.zona` | `America/Sao_Paulo` | Fuso horário das regras de agenda |
| `app.agenda.passo-minutos` | `10` | Intervalo entre os horários de início possíveis |
| `app.agenda.antecedencia-minutos` | `60` | Antecedência mínima para agendar |
| `app.agenda.almoco-inicio` / `almoco-fim` | `12:00` / `13:00` | Intervalo de almoço |
| `app.agenda.expediente.<DIA>` | seg–sex `08:00-18:00`, sáb `08:00-12:00` | Expediente de cada dia da semana; um dia sem linha fica fechado |
| `app.agenda.feriados` | — | Datas ISO sem atendimento, separadas por vírgula |
| `app.convite.validade` | `7d` | Validade do link de convite |

### Procedimentos (`procedimentos.yml`)

Os procedimentos e o tempo de cada um ficam no `procedimentos.yml`, na raiz do projeto. Sem esse arquivo, a aplicação não sobe. Para incluir ou ajustar um procedimento, basta editar o arquivo e **reiniciar o backend**, sem alterar código:

```yaml
app:
  procedimentos:
    AVALIACAO: { nome: Avaliação, minutos: 20 }
    CANAL:     { nome: Canal,     minutos: 40 }
```

- As telas mostram os procedimentos na mesma ordem das linhas do arquivo.
- O código do procedimento usa só `A-Z`, `0-9` e `_` e tem até 20 caracteres.
- `AVALIACAO` é obrigatório, porque é o único procedimento que o paciente pode agendar.
- `minutos` precisa ser positivo, **múltiplo de `app.agenda.passo-minutos`** e caber na maior janela contínua de trabalho (o expediente sem o almoço). Se alguma regra for violada, a inicialização falha com uma mensagem em português.
- As durações de `LIMPEZA`, `EXTRACAO` e `OUTROS` estão **provisórias** em 30 minutos. Ajuste-as.
- Cada consulta guarda a duração que valia quando foi criada, então mudar o arquivo não altera consultas já marcadas. Consultas antigas, criadas antes do catálogo, valem 30 minutos. Se um código sair do arquivo, as consultas que o usam continuam nas telas, mas mostram o código no lugar do nome.

## Regras de negócio

- **Papéis:** `PACIENTE`, `DENTISTA` e `ADMIN`. O `ADMIN` existe só na tabela `login`, sem perfil, e nunca pode ser criado pelo cadastro.
- **A identidade vem do token, nunca da requisição:** o papel e o dono da agenda são lidos do JWT e do banco, nunca do corpo ou da URL.
- **Paciente:** agenda só `AVALIACAO`, com um dentista do **seu** consultório (o servidor confere; se o consultório tem um só dentista, ele já vem selecionado). O paciente cancela só as próprias consultas.
- **Dentista:** agenda qualquer procedimento na própria agenda, informando o nome do paciente, e cancela qualquer consulta da sua agenda.
- **Horários:** a consulta precisa começar num horário da grade (`passo-minutos`), caber inteira num período de trabalho e não sobrepor outra consulta do mesmo dentista. Na criação, o servidor trava a agenda do dentista, para que dois pedidos simultâneos não marquem o mesmo horário. Dentistas diferentes podem ter consultas no mesmo horário.
- **Agenda semanal:** a tela mostra de segunda a sexta. No sábado e no domingo, mostra a semana útil **seguinte**, então "Hoje" no fim de semana leva à próxima semana. Nos horários livres, o botão "+" abre um formulário com nome do paciente, procedimento (os que não cabem no tempo livre ficam desabilitados) e observações. Todas as regras de horário ficam no servidor; o frontend não as reimplementa.

### Convite de dentistas

Qualquer dentista do consultório gera um link em **Início → Convidar dentista**:

1. O servidor gera um token aleatório de 32 bytes e devolve o link `https://seu-site/convite/<token>` **uma única vez**. No banco fica só o hash SHA-256 do token.
2. Quem abre o link vê o nome do consultório e se cadastra como dentista, já vinculado a ele.
3. O link é de uso único (o uso é registrado de forma atômica), vale 7 dias e pode ser excluído na mesma tela, o que apaga a linha do banco. Um link inexistente, vencido, já usado ou excluído recebe sempre a mesma resposta: 404, "Convite inválido ou expirado.".

## API

O JWT vai no cabeçalho `Authorization: Bearer <token>` e expira em 30 minutos.

### Públicos (sem token)

| Método | Rota | Descrição |
|---|---|---|
| `POST` | `/api/cadastro` | Cadastro de paciente ou dentista (detalhes abaixo) |
| `POST` | `/api/auth/login` | Login, devolve o JWT |
| `GET` | `/api/cidades` | Cidades atendidas, ex.: `["Pouso Alegre"]` |
| `GET` | `/api/consultorios?cidade=&busca=&pagina=&tamanho=` | Busca de consultórios. Responde `{ itens: [{ id, nome, cidade }], temMais }`. `cidade` é obrigatória; `busca` filtra por parte do nome, sem diferenciar maiúsculas; `tamanho` vale 20 por padrão, com máximo de 50 |
| `GET` | `/api/convites/publico/{token}` | Dados do convite: `{ nomeConsultorio, cidade }` |

**Cadastro:** `tipoUsuario` é obrigatório e aceita `PACIENTE` ou `DENTISTA`.
- O **paciente** envia o `consultorioId`.
- O **dentista** envia `cidade` e `nomeConsultorio`. O login, o consultório e o dentista são criados na mesma transação. Se já existir um consultório com esse nome na cidade, a resposta é 409 no campo `nomeConsultorio`.
- Um **dentista convidado** envia o `conviteToken`. Nesse caso, `cidade` e `nomeConsultorio` são ignorados.

### Autenticados

| Método | Rota | Quem usa | Descrição |
|---|---|---|---|
| `GET` | `/api/auth/me` | todos | Dados do usuário logado |
| `GET` | `/api/procedimentos` | todos | O dentista recebe todos os procedimentos; o paciente recebe só `AVALIACAO` |
| `GET` | `/api/consultas` | todos | Consultas do usuário |
| `POST` | `/api/consultas` | todos | Cria uma consulta |
| `DELETE` | `/api/consultas/{id}` | todos | Cancela uma consulta |
| `GET` | `/api/consultas/disponibilidade?mes=aaaa-MM&dentistaId=&tipo=` | todos | Dias do mês que têm horários livres |
| `GET` | `/api/consultas/horarios?data=aaaa-MM-dd&dentistaId=&tipo=` | todos | Horários livres de um dia |
| `GET` | `/api/consultas/dentistas` | paciente | Dentistas do consultório do paciente |
| `GET` | `/api/consultas/agenda?data=aaaa-MM-dd` | dentista | Agenda de um dia |
| `GET` | `/api/consultas/agenda/semana?data=aaaa-MM-dd` | dentista | Agenda da semana útil (segunda a sexta) que contém a data |
| `GET` / `POST` | `/api/convites` | dentista | Lista ou cria convites |
| `DELETE` | `/api/convites/{id}` | dentista | Exclui um convite |

Em `disponibilidade` e `horarios`, `tipo` vale `AVALIACAO` por padrão. Para o paciente, o servidor sempre usa `AVALIACAO`, qualquer que seja o valor enviado.

As rotas de agenda devolvem `passoMinutos`, os `periodos` de trabalho de cada dia e um item para cada horário da grade que não esteja dentro de uma consulta. O item é **ocupado** (com `duracaoMinutos`) ou **livre** (com `minutosLivres` e `agendavel`).

## Modelo de dados

| Tabela | Conteúdo |
|---|---|
| `login` | Conta de acesso de todos os usuários: `email` (único, normalizado), `password` (BCrypt), `role`, `ativo` e `criado_em`. O id do login é o `sub` do JWT. |
| `patient` | Perfil do paciente: `nome`, `login_id` (único) e `consultorio_id`. |
| `dentist` | Perfil do dentista, que é o dono de uma agenda: `nome`, `login_id` (único) e `consultorio_id`. Um consultório pode ter vários dentistas. |
| `consultorio` | `nome`, `cidade` e `chave_nome` (o nome em minúsculas e sem espaços repetidos). A combinação de cidade e chave é única. |
| `convite` | Convite de dentista: `token_hash` (SHA-256), `expira_em` e `usado_em`. |
| `consulta` | `dentista_id` (dono da agenda), `paciente_id` (preenchido só quando o próprio paciente agenda), `nome_paciente`, `data_hora`, `tipo` (código do procedimento), `duracao_minutos` e `observacoes`. A restrição `uk_consulta_dentista_data_hora` impede dois horários iguais para o mesmo dentista. |

As tabelas são criadas e atualizadas pelo Hibernate (`ddl-auto=update`). Como o `update` nunca remove restrições antigas, a classe `LimpezaDeEsquemaLegado` apaga na inicialização as que o modelo não usa mais. Hoje ela remove só a `uk_dentist_consultorio`, do tempo em que cada consultório tinha um único dentista.

## Testes

```bash
./mvnw test          # backend
cd frontend && npm test   # frontend
```

> ⚠️ Os testes `*IntegrationTest` e `OdontologicoApplicationTests` usam o banco configurado no `.env`. Eles revertem os dados no final, mas, por causa do `ddl-auto=update`, **podem alterar o esquema do banco**. Use um banco de desenvolvimento, nunca o de produção.

Para rodar só os testes que não usam banco:

```bash
./mvnw test "-Dtest=!*IntegrationTest,!OdontologicoApplicationTests"
```

Para rodar todos os testes num Postgres descartável, com Docker:

```bash
docker run -d --name pg-teste -e POSTGRES_PASSWORD=teste -e POSTGRES_DB=odonto -p 55432:5432 postgres:16-alpine
DB_HOST=localhost DB_PORT=55432 DB_NAME=odonto DB_USERNAME=postgres DB_PASSWORD=teste ./mvnw test
docker rm -f pg-teste
```

## Segurança

O que já está implementado:

- Senhas guardadas com BCrypt e JWT HS256 que expira em 30 minutos.
- Limite de tentativas de login (5 falhas por e-mail e 30 por IP a cada 15 minutos) e de cadastro (10 por IP por hora), ajustável em `app.security.rate-limit.*`.
- Tokens de convite guardados só como hash.
- RLS ativo no Supabase (`docs/seguranca-rls.sql`).
- Log de SQL desligado por padrão.

Pendente antes de ir para produção:

- **O cadastro de dentista sem convite está aberto.** Qualquer pessoa pode criar um consultório e ver os nomes dos pacientes que se cadastrarem nele. O plano é validar o CRO por uma API externa antes de liberar esse cadastro (há um `TODO` em `PatientRegistrationService`).
