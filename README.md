# ASSEMBLER

Montador (assembler) da linguagem Assembly **Hack** do curso **nand2tetris** (projeto 6). O objetivo é ler um arquivo `.asm` e gerar o `.hack` equivalente, em binário, que pode ser executado no CPUEmulator.

> **Estado atual:** já estão prontas as três partes do montador: o **Parser**, que lê o `.asm` e separa cada instrução em partes, a **SymbolTable**, que troca rótulos e variáveis pelos seus endereços, e o **Code**, que traduz cada parte da instrução para binário. Falta o programa principal que junta as três e grava o `.hack` (veja a seção 8).

## 1. Integrantes

- **Raylan Bruno Santana Carvalho** — Matrícula: `20260001132`
- **Kauan Guilherme Alves Pinheiro Santos** — Matrícula: `20260001160`

## 2. Pré-requisitos

- **JDK 21 ou superior** (o código usa `record` e `sealed interface`)
- **Maven 3.9 ou superior (opcional)**: só é necessário para rodar os testes unitários em JUnit 5. Sem o Maven, o projeto compila e roda normalmente com `javac` e `java`, e cada classe se confere pelo próprio autoteste (seção 5).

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
├── src/                             Código-fonte do montador
│   ├── code/                        Tradução para binário
│   │   └── Code.java                Converte dest, comp, jump e endereços em bits
│   ├── parser/                      Leitura e análise do .asm
│   │   └── Parser.java              Limpa cada linha e separa as instruções A, C e rótulos
│   └── symboltable/                 Resolução de símbolos
│       └── SymbolTable.java         Troca rótulos e variáveis pelos seus endereços
└── test/
    ├── unit/                        Testes unitários (JUnit 5, rodados pelo Maven)
    │   └── ParserTest.java          Testes do Parser
    └── validation/project6/         Programas oficiais do projeto 6 (Add, Max, Rect, Pong)
```

> O projeto não usa o layout padrão do Maven (`src/main/java`). O `pom.xml` aponta o código para `src/` e os testes para `test/`.

## 4. Como funciona

O montador trabalha em etapas. As três primeiras já existem:

```
arquivo.asm ──► Parser ──► SymbolTable ──► Code ──► Programa principal ──► arquivo.hack
```

1. O **Parser** lê o texto e devolve uma lista de instruções já separadas em partes.
2. A **SymbolTable** recebe essa lista e devolve outra, sem os rótulos e com todos os endereços em número.
3. O **Code** traduz cada parte (`dest`, `comp`, `jump` e o endereço da instrução A) para bits.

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

## 5. Rodando os testes

O projeto pode ser testado **com ou sem o Maven**.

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

### Autotestes (sem Maven)

Não precisa de Maven nem de nenhuma biblioteca, só do JDK. Cada classe tem um **autoteste** no próprio `main`: rodar a classe sem argumentos confere todos os casos e mostra `ok`. Se algum caso falhar, o programa para com um `AssertionError` mostrando o que veio e o que era esperado.

#### Windows (PowerShell)

Na raiz do projeto:

```powershell
javac -encoding UTF-8 -d out src/parser/Parser.java src/symboltable/SymbolTable.java src/code/Code.java
java -cp out parser.Parser
java -cp out symboltable.SymbolTable
java -cp out code.Code
```

> O `-encoding UTF-8` é necessário porque o código tem acentos, e o Windows às vezes lê o arquivo com outra codificação.

#### Linux

Na raiz do projeto, os comandos são os mesmos:

```bash
javac -encoding UTF-8 -d out src/parser/Parser.java src/symboltable/SymbolTable.java src/code/Code.java
java -cp out parser.Parser
java -cp out symboltable.SymbolTable
java -cp out code.Code
```

O que os testes cobrem:

- **`Parser`**: os casos do critério de conclusão (`@100`, `D=M`, `0;JMP` e `D=D+1;JGT // teste`), espaços no meio da instrução (`  AM = M - 1  `), rótulo com comentário (`(LOOP) // início`), instrução A com símbolo (`@LOOP`), os métodos `decimal()` e `isNumber()`, e linhas vazias ou só com comentário.
- **`SymbolTable`**: variáveis (`@i` → 16, `@j` → 17), rótulo declarado antes do uso (`@LOOP` → 2), rótulo usado antes de ser declarado (`@END` → 8), símbolos predefinidos (`@SCREEN` → 16384, `@R5` → 5), número comum (`@7` continua 7), remoção das linhas de rótulo e erro com rótulo repetido.
- **`Code`**: `dest` e `jump` ausentes (`null` e vazio → `000`), `dest("AMD")` → `111`, `jump("JMP")` → `111`, `comp` com bit `a=0` (`0`, `D+A`) e `a=1` (`D+M`, `!M`), e os limites de `toBinary15` (0, 1 e 32767).

## 6. Lendo um arquivo `.asm`

Depois de compilar (seção 5), passe o caminho de um `.asm` para o `Parser`. Ele mostra cada instrução separada em partes, uma por linha:

```bash
java -cp out parser.Parser caminho/para/Programa.asm
```

Com o programa de exemplo da seção 4, a saída começa assim:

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

Os comentários, as linhas vazias e os espaços já foram removidos. A troca dos símbolos pelos endereços ainda não aparece na linha de comando: por enquanto, a `SymbolTable` é usada pelo código, com `new SymbolTable().resolve(Parser.parseFile(caminho))`.

## 7. Resultados esperados

Ao rodar `mvn test` (seção 5), o fim da saída deve ser:

```
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

Ao rodar os autotestes, cada classe deve mostrar apenas:

```
ok
```

Na leitura de um arquivo (seção 6), o resultado esperado para cada tipo de linha é:

| Linha no `.asm` | Saída do `Parser` |
|---|---|
| `// comentário` ou linha em branco | (ignorada) |
| `@100` | `A[value=100]` |
| `@LOOP` | `A[value=LOOP]` |
| `D=M` | `C[dest=D, comp=M, jump=null]` |
| `0;JMP` | `C[dest=null, comp=0, jump=JMP]` |
| `D=D+1;JGT // teste` | `C[dest=D, comp=D+1, jump=JGT]` |
| `(LOOP)` | `L[symbol=LOOP]` |

## 8. Funcionalidades implementadas

- [x] Leitura do arquivo `.asm` linha a linha
- [x] Remoção de comentários (inteiros e no fim da linha), espaços e linhas vazias
- [x] Instrução A (`@xxx`), com valor decimal ou símbolo
- [x] Instrução C (`dest=comp;jump`), com `dest` e `jump` opcionais
- [x] Rótulos (`(RÓTULO)`)
- [x] Tabela de símbolos com os símbolos predefinidos (`SP`, `R0`–`R15`, `SCREEN`, `KBD`…)
- [x] Resolução de rótulos e variáveis em duas passadas (variáveis a partir de 16)
- [x] Erro para rótulo declarado duas vezes
- [x] Testes unitários do `Parser` com JUnit 5 (opcionais, rodados pelo Maven)
- [x] Tradução de `dest`, `comp` e `jump` para binário (módulo `Code`)
- [x] Conversão do endereço da instrução A para 15 bits
- [ ] Programa principal que lê o `.asm` e grava o `.hack`
- [ ] Validação com os programas oficiais do projeto 6 (`Add`, `Max`, `Rect`, `Pong`)

## 9. Resultado dos testes

Resultado do `mvn test`: **5 testes, 0 falhas**.

| Classe de teste | O que foi conferido | Resultado |
|---|---|---|
| `ParserTest` (JUnit 5) | `clean`, instruções A e C, rótulos e `parseFile` | ✅ 5/5 passaram |

Resultado dos autotestes: **as três classes mostraram `ok`**.

| Classe | O que foi conferido | Resultado |
|---|---|---|
| `Parser` | Instruções A, C e rótulos, comentários, espaços e linhas vazias | ✅ Passou |
| `SymbolTable` | Predefinidos, rótulos, variáveis e rótulo repetido | ✅ Passou |
| `Code` | `dest`, `comp` (bit `a` = 0 e 1), `jump` e limites de `toBinary15` | ✅ Passou |
