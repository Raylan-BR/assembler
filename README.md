# ASSEMBLER

Montador (assembler) da linguagem Assembly **Hack** do curso **nand2tetris** (projeto 6). O objetivo é ler um arquivo `.asm` e gerar o `.hack` equivalente, em binário, que pode ser executado no CPUEmulator.

> **Estado atual:** o montador está completo. O **Parser** lê o `.asm` e separa cada instrução em partes, a **SymbolTable** troca rótulos e variáveis pelos seus endereços, o **Code** traduz cada parte da instrução para binário e o **Assembler** junta as três e grava o `.hack`.

Link do Vídeo: [Clique aqui](https://drive.google.com/file/d/1gGvwt4R1Et0EQqp0PUJvLIh4dWplMsMT/view?usp=sharing).

## 1. Integrantes

- **Raylan Bruno Santana Carvalho** — Matrícula: `20260001132`
- **Kauan Guilherme Alves Pinheiro Santos** — Matrícula: `20260001160`

## 2. Pré-requisitos

- **JDK 21 ou superior** (o código usa `record`, `sealed interface` e `switch` com padrões)
- **Bash (opcional)**: para usar o script `assembler`. No Windows, use o Git Bash ou o WSL.
- **Maven 3.9 ou superior (opcional)**: necessário para rodar os testes unitários em JUnit 5 e para a primeira compilação feita pelo script `assembler`. Sem o Maven, o projeto compila e roda normalmente com `javac` e `java`, e cada classe se confere pelo próprio autoteste (seção 6).

Para conferir:

```bash
java -version
javac -version
mvn -version   # só se for usar o Maven
```

## 3. Estrutura do projeto

```
assembler/                           Raiz do projeto
├── README.md                        Esta documentação
├── pom.xml                          Configuração do Maven (JUnit 5, Java 21)
├── assembler                        Script bash que compila (se preciso) e roda o montador
├── .gitignore                       Ignora out/, target/ e os .hack gerados
├── src/                             Código-fonte do montador
│   ├── assembler/                   Programa principal
│   │   └── Assembler.java           Junta Parser, SymbolTable e Code e grava o .hack
│   ├── code/                        Tradução para binário
│   │   └── Code.java                Converte dest, comp, jump e endereços em bits
│   ├── parser/                      Leitura e análise do .asm
│   │   └── Parser.java              Limpa cada linha e separa as instruções A, C e rótulos
│   └── symboltable/                 Resolução de símbolos
│       └── SymbolTable.java         Troca rótulos e variáveis pelos seus endereços
└── test/
    ├── unit/                        Testes unitários (JUnit 5, rodados pelo Maven)
    │   └── ParserTest.java          Testes do Parser
    └── validation/project6/         Programas oficiais do projeto 6
        ├── add/
        │   └── Add.asm              Soma 2 + 3 (sem símbolos)
        ├── max/
        │   ├── Max.asm              Maior de dois números (com símbolos)
        │   └── MaxL.asm             Mesmo programa, sem símbolos
        ├── rect/
        │   ├── Rect.asm             Desenha um retângulo na tela (com símbolos)
        │   └── RectL.asm            Mesmo programa, sem símbolos
        └── pong/
            ├── Pong.asm             Jogo Pong (com símbolos)
            └── PongL.asm            Mesmo programa, sem símbolos
```

Pastas e arquivos gerados ao compilar e rodar (não vão para o Git):

| Caminho | Gerado por |
|---|---|
| `target/` | Maven (`mvn compile`, `mvn test`) e pelo script `assembler` |
| `out/` | `javac -d out ...` (Windows e autotestes) |
| `*.hack` | O montador, na mesma pasta do `.asm` |

> O projeto não usa o layout padrão do Maven (`src/main/java`). O `pom.xml` aponta o código para `src/` e os testes para `test/`.

## 4. Como funciona

O montador trabalha em etapas:

```
arquivo.asm ──► Parser ──► SymbolTable ──► Code ──► Assembler ──► arquivo.hack
```

1. O **Parser** lê o texto e devolve uma lista de instruções já separadas em partes.
2. A **SymbolTable** recebe essa lista e devolve outra, sem os rótulos e com todos os endereços em número.
3. O **Code** traduz cada parte (`dest`, `comp`, `jump` e o endereço da instrução A) para bits.
4. O **Assembler** monta a linha de 16 bits de cada instrução e grava o `.hack` ao lado do `.asm`.

### Parser

O `Parser` percorre o arquivo **linha a linha**:

1. **`clean(linha)`** remove o comentário `//`, inclusive quando ele está no fim de uma linha de código, e todos os espaços em branco. Assim, `D = D + 1 ; JGT // teste` vira `D=D+1;JGT`.
2. Linhas que ficam vazias depois da limpeza (linhas em branco ou só com comentário) são **ignoradas**.
3. **`parseInstruction(instrução)`** classifica cada instrução e separa seus campos.
4. **`parseFile(caminho)`** junta tudo: lê o arquivo e devolve a lista de instruções.

Cada instrução vira um de três tipos (`record`s Java):

| Instrução | Tipo | Campos | Exemplo |
|---|---|---|---|
| `@xxx` | `A` | `value`: o número decimal ou o nome do símbolo | `@100` → `A[value=100]` |
| `dest=comp;jump` | `C` | `dest`, `comp`, `jump` (`dest` e `jump` são `null` quando ausentes) | `D=D+1;JGT` → `C[dest=D, comp=D+1, jump=JGT]` |
| `(RÓTULO)` | `L` | `symbol`: o nome do rótulo | `(LOOP)` → `L[symbol=LOOP]` |

Na instrução **C**, o `dest` e o `jump` são opcionais:

| Linha | `dest` | `comp` | `jump` |
|---|---|---|---|
| `D=M` | `D` | `M` | `null` |
| `0;JMP` | `null` | `0` | `JMP` |
| `D=D+1;JGT // teste` | `D` | `D+1` | `JGT` |

Na instrução **A**, o valor fica guardado como texto, porque pode ser um número (`@100`) ou um símbolo (`@LOOP`, `@i`). Dois métodos ajudam a usar esse valor:

- `isNumber()` diz se o valor é um número.
- `decimal()` devolve o número como `int`.

### SymbolTable

Um **símbolo** é um nome usado no lugar de um endereço. Existem três tipos:

- **Predefinidos:** já vêm na tabela desde o início.
- **Rótulos:** declarados com `(NOME)`. Marcam a posição de uma instrução no programa e servem como destino de saltos.
- **Variáveis:** qualquer outro nome usado em `@nome`. Cada variável nova recebe um endereço da RAM a partir de 16.

**Símbolos predefinidos:**

| Símbolo | Endereço |
|---|---|
| `SP`, `LCL`, `ARG`, `THIS`, `THAT` | 0, 1, 2, 3, 4 |
| `R0` … `R15` | 0 … 15 |
| `SCREEN` | 16384 |
| `KBD` | 24576 |

O método **`resolve(programa)`** lê o programa **duas vezes**:

1. **Primeira passada:** conta as instruções A e C (os rótulos não ocupam espaço, porque não viram código) e anota cada `(RÓTULO)` com o endereço da instrução logo abaixo dele. Por isso dá para usar um rótulo antes de ele ser declarado.
2. **Segunda passada:** troca cada `@símbolo` pelo seu endereço. Se o nome não estiver na tabela, ele é uma variável nova e recebe o próximo endereço livre (16, 17, 18…).

O resultado é o programa **sem as linhas de rótulo** e com **todas as instruções A em número**. Um rótulo declarado duas vezes lança `IllegalArgumentException`.

**Exemplo** (programa que soma 1 + 2 + … + 10):

```asm
@i          // 0   i é variável      → @16
M=1         // 1
@sum        // 2   sum é variável    → @17
M=0         // 3
(LOOP)      //     LOOP = 4 (endereço da próxima instrução)
@i          // 4                     → @16
D=M         // 5
@10         // 6   já é número       → @10
D=D-A       // 7
@END        // 8   END é rótulo      → @18 (declarado mais abaixo)
D;JGT       // 9
@i          // 10                    → @16
D=M         // 11
@sum        // 12                    → @17
M=D+M       // 13
@i          // 14                    → @16
M=M+1       // 15
@LOOP       // 16                    → @4
0;JMP       // 17
(END)       //     END = 18
@END        // 18                    → @18
0;JMP       // 19
```

### Code

O `Code` traduz as partes de cada instrução para binário, consultando tabelas fixas da especificação Hack. Ele tem quatro métodos:

| Método | Entrada | Saída | Exemplo |
|---|---|---|---|
| `dest(mnemônico)` | `dest` da instrução C | 3 bits | `AMD` → `111`; `null` → `000` |
| `comp(mnemônico)` | `comp` da instrução C | 7 bits (bit `a` + 6 bits da ULA) | `D+A` → `0000010`; `D+M` → `1000010` |
| `jump(mnemônico)` | `jump` da instrução C | 3 bits | `JMP` → `111`; `null` → `000` |
| `toBinary15(valor)` | endereço da instrução A (0 a 32767) | 15 bits, com zeros à esquerda | `1` → `000000000000001` |

- `dest` e `jump` são opcionais: `null` ou vazio vira `000`.
- O primeiro bit de `comp` é o bit **`a`**: `0` quando a operação usa `A`, `1` quando usa `M` (por exemplo, `D+A` → `0000010` e `D+M` → `1000010`).
- Um mnemônico que não existe na tabela, um `comp` vazio ou um valor fora de 0 a 32767 lançam `IllegalArgumentException`.

Com esses métodos, a linha de 16 bits de cada instrução fica assim:

| Instrução | Formato | Exemplo |
|---|---|---|
| A | `0` + `toBinary15(valor)` | `@2` → `0000000000000010` |
| C | `111` + `comp` + `dest` + `jump` | `D=D+A` → `111` `0000010` `010` `000` = `1110000010010000` |

### Assembler

O `Assembler` é o programa principal. Ele junta as três partes:

1. **`main(args)`** recebe o caminho do `.asm`, chama `Parser.parseFile` e passa a lista para `assemble`.
2. **`assemble(instruções)`** chama `new SymbolTable().resolve(...)` e traduz cada instrução com o `Code`, usando os formatos da tabela acima.
3. O resultado é gravado em um arquivo com o mesmo nome e a extensão trocada para `.hack`, na mesma pasta do `.asm` (`Pong.asm` → `Pong.hack`). Se o arquivo já existir, ele é sobrescrito.

### Vendo a saída do Parser

Para ver como o `Parser` separa cada instrução, sem gerar o `.hack`, compile com `javac` (seção 5) e passe o caminho de um `.asm` para ele. Ele mostra cada instrução separada em partes, uma por linha:

```bash
java -cp out parser.Parser caminho/para/Programa.asm
```

Com o programa de exemplo da seção SymbolTable (acima), a saída começa assim:

```
A[value=i]
C[dest=M, comp=1, jump=null]
A[value=sum]
C[dest=M, comp=0, jump=null]
L[symbol=LOOP]
A[value=i]
C[dest=D, comp=M, jump=null]
...
```

Os comentários, as linhas vazias e os espaços já foram removidos. Os símbolos ainda aparecem como nomes, porque a troca pelos endereços é feita depois, pela `SymbolTable`.

O resultado esperado para cada tipo de linha é:

| Linha no `.asm` | Saída do `Parser` |
|---|---|
| `// comentário` ou linha em branco | (ignorada) |
| `@100` | `A[value=100]` |
| `@LOOP` | `A[value=LOOP]` |
| `D=M` | `C[dest=D, comp=M, jump=null]` |
| `0;JMP` | `C[dest=null, comp=0, jump=JMP]` |
| `D=D+1;JGT // teste` | `C[dest=D, comp=D+1, jump=JGT]` |
| `(LOOP)` | `L[symbol=LOOP]` |

## 5. Executando o montador

O montador recebe o caminho de um `.asm` e grava o `.hack` na mesma pasta, com o mesmo nome (`Pong.asm` → `Pong.hack`). Se o `.hack` já existir, ele é sobrescrito. Todos os comandos abaixo são rodados na raiz do projeto.

### Linux (script `assembler`)

```bash
./assembler test/validation/project6/pong/Pong.asm
```

Saída:

```
Arquivo gerado com sucesso: test/validation/project6/pong/Pong.hack
```

O que o script faz:

1. Se a pasta `target/classes` ainda não existe, compila o projeto com `mvn compile` (só na primeira vez).
2. Roda `java -cp target/classes assembler.Assembler` com o caminho recebido.

- Se der "permissão negada", rode `chmod +x assembler` uma vez.
- O script precisa do **Maven** para a primeira compilação.

> **Atenção:** o script só compila quando `target/classes` não existe. Depois de mudar o código, rode `mvn clean compile` antes de usar o script de novo, senão ele roda a versão antiga.

Para montar todos os programas do projeto 6 de uma vez:

```bash
for f in test/validation/project6/*/*.asm; do ./assembler "$f"; done
```

### Windows (PowerShell)

O script é bash e não funciona no PowerShell nem no `cmd` (o Windows tenta abrir o arquivo em vez de executar). No Windows, compile com `javac` e chame o `Assembler` direto:

```powershell
javac -encoding UTF-8 -d out src/parser/Parser.java src/symboltable/SymbolTable.java src/code/Code.java src/assembler/Assembler.java
java -cp out assembler.Assembler test/validation/project6/pong/Pong.asm
```

Saída:

```
Arquivo gerado com sucesso: test\validation\project6\pong\Pong.hack
```

- O primeiro comando compila o projeto para a pasta `out`. Rode de novo sempre que mudar o código.
- O segundo monta o arquivo. Para montar outro programa, troque só o caminho do `.asm`.
- Não precisa de Maven. Os mesmos comandos também funcionam no Linux.
- O `-encoding UTF-8` é necessário porque o código tem acentos, e o Windows às vezes lê o arquivo com outra codificação.
- Se preferir usar o script no Windows, rode pelo **Git Bash** ou pelo **WSL**.

### O arquivo gerado

O `.hack` tem uma linha de 16 bits por instrução A ou C (os rótulos não geram linha). Para o `Add.asm`, o início é:

```
0000000000000010
1110110000010000
0000000000000011
1110000010010000
...
```

> Os arquivos `.hack` gerados não vão para o Git (estão no `.gitignore`).

## 6. Testes

O projeto pode ser testado de três formas: testes unitários com Maven, autotestes sem Maven e a montagem dos programas oficiais do projeto 6.

### Testes unitários (JUnit 5, com Maven)

Os testes unitários ficam em `test/unit/` e usam **JUnit 5**. Na raiz do projeto (Windows ou Linux):

```bash
mvn test
```

O Maven compila o código de `src/` e os testes de `test/`, roda todas as classes terminadas em `Test` e mostra o resumo no fim. O relatório de cada classe fica em `target/surefire-reports/`.

Para rodar só uma classe de teste:

```bash
mvn test -Dtest=ParserTest
```

O que o **`ParserTest`** confere:

| Teste | O que verifica |
|---|---|
| `cleanRemoveComentarioEEspacos` | `clean` remove comentário inteiro, comentário no fim da linha, espaços e tabs |
| `instrucaoA` | `@100`, `@LOOP` e `@R0` viram `A`; `isNumber()` e `decimal()` |
| `instrucaoC` | `D=M`, `0;JMP`, `D=D+1;JGT`, `AMD=!A`, `D;JLE`, `M=D\|M` e espaços no meio (`AM = M - 1`) |
| `rotulo` | `(LOOP)` e `(END) // fim` viram `L` |
| `parseFileIgnoraComentariosELinhasVazias` | `parseFile` lê um `.asm` temporário e ignora comentários e linhas vazias |

Resultado esperado no fim da saída:

```
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

Resultado: **5 testes, 0 falhas**.

| Classe de teste | O que foi conferido | Resultado |
|---|---|---|
| `ParserTest` (JUnit 5) | `clean`, instruções A e C, rótulos e `parseFile` | ✅ 5/5 passaram |

### Autotestes (sem Maven)

Não precisa de Maven nem de nenhuma biblioteca, só do JDK. Cada classe tem um **autoteste** no próprio `main`: rodar a classe sem argumentos confere todos os casos e mostra `ok`. Se algum caso falhar, o programa para com um `AssertionError` mostrando o que veio e o que era esperado.

Os comandos são os mesmos no Windows (PowerShell) e no Linux:

```bash
javac -encoding UTF-8 -d out src/parser/Parser.java src/symboltable/SymbolTable.java src/code/Code.java src/assembler/Assembler.java
java -cp out parser.Parser
java -cp out symboltable.SymbolTable
java -cp out code.Code
java -cp out assembler.Assembler
```

O que os autotestes cobrem:

- **`Parser`**: os casos do critério de conclusão (`@100`, `D=M`, `0;JMP` e `D=D+1;JGT // teste`), espaços no meio da instrução (`  AM = M - 1  `), rótulo com comentário (`(LOOP) // início`), instrução A com símbolo (`@LOOP`), os métodos `decimal()` e `isNumber()`, e linhas vazias ou só com comentário.
- **`SymbolTable`**: variáveis (`@i` → 16, `@j` → 17), rótulo declarado antes do uso (`@LOOP` → 2), rótulo usado antes de ser declarado (`@END` → 8), símbolos predefinidos (`@SCREEN` → 16384, `@R5` → 5), número comum (`@7` continua 7), remoção das linhas de rótulo e erro com rótulo repetido.
- **`Code`**: `dest` e `jump` ausentes (`null` e vazio → `000`), `dest("AMD")` → `111`, `jump("JMP")` → `111`, `comp` com bit `a=0` (`0`, `D+A`) e `a=1` (`D+M`, `!M`), e os limites de `toBinary15` (0, 1 e 32767).
- **`Assembler`**: monta de ponta a ponta um programa com instruções A e C, símbolo predefinido (`@R0` → 0) e rótulo (`@END` → 6), e compara as 8 linhas de 16 bits com o esperado.

Resultado esperado: `Parser`, `SymbolTable` e `Code` mostram apenas `ok`, e o `Assembler` mostra:

```
ok (uso: java assembler.Assembler <arquivo.asm>)
```

Resultado: **as quatro classes mostraram `ok`**.

| Classe | O que foi conferido | Resultado |
|---|---|---|
| `Parser` | Instruções A, C e rótulos, comentários, espaços e linhas vazias | ✅ Passou |
| `SymbolTable` | Predefinidos, rótulos, variáveis e rótulo repetido | ✅ Passou |
| `Code` | `dest`, `comp` (bit `a` = 0 e 1), `jump` e limites de `toBinary15` | ✅ Passou |
| `Assembler` | Montagem de ponta a ponta de um programa pequeno | ✅ Passou |

### Validação com os programas do projeto 6

Cada programa com símbolos tem uma versão `L` sem símbolos. Montando as duas versões (seção 5), os dois `.hack` gerados saíram **idênticos** (conferido com `cmp`), o que mostra que rótulos e variáveis foram resolvidos corretamente:

| Programa | Linhas no `.hack` | Comparação com a versão `L` | Resultado |
|---|---|---|---|
| `Add` | 6 | (não tem versão `L`) | ✅ Gerado |
| `Max` | 16 | `Max.hack` = `MaxL.hack` | ✅ Idênticos |
| `Rect` | 25 | `Rect.hack` = `RectL.hack` | ✅ Idênticos |
| `Pong` | 27483 | `Pong.hack` = `PongL.hack` | ✅ Idênticos |
