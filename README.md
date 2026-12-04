# MatrixCalculator

Calculadora de matrizes para navegador e terminal, com uma biblioteca Java de precisão dupla. O projeto foi criado para praticar arquitetura de software e cálculo matricial.

## 1. Baixar o projeto

**Por ZIP** — Abra o [repositório no GitHub](https://github.com/palumbos/MatrixCalculator), clique em **Code → Download ZIP** e extraia o arquivo. Abra a pasta extraída e localize o arquivo `pom.xml`. Essa pasta é a raiz do projeto e será usada nos próximos passos.

**Por Git** — Se você já tem o Git, abra o PowerShell no Windows ou o terminal no Linux. Execute os comandos abaixo na pasta em que deseja guardar o projeto.

```sh
git clone https://github.com/palumbos/MatrixCalculator.git
cd MatrixCalculator
```

## 2. Instalar o Java e o Maven

Para compilar, você precisa de um **JDK 17 ou superior** e do **Apache Maven**.

### Windows (PowerShell)

1. Baixe o instalador `.msi` do [Eclipse Temurin JDK 17](https://adoptium.net/temurin/releases/?version=17) para Windows. Na instalação, habilite as opções de adicionar o Java ao `PATH` e definir `JAVA_HOME`. Veja os detalhes na [documentação do instalador](https://adoptium.net/installation/windows).
2. Baixe o **Binary zip archive** do [Apache Maven](https://maven.apache.org/download.cgi) e extraia-o em uma pasta de sua escolha. Copie o caminho da pasta `bin` que contém o arquivo `mvn.cmd`.
3. No menu Iniciar, pesquise por **variáveis de ambiente** e abra **Editar as variáveis de ambiente para sua conta**. Edite a variável de usuário `Path`, clique em **Novo** e adicione o caminho da pasta `bin` do Maven. Abra um novo PowerShell para carregar a configuração. Consulte as [instruções do Maven para Windows](https://maven.apache.org/guides/getting-started/windows-prerequisites.html).

### Linux (Ubuntu e Debian)

No Ubuntu 22.04 ou 24.04, instale os pacotes abaixo pelo terminal. Consulte o [pacote OpenJDK 17 do Ubuntu](https://packages.ubuntu.com/jammy/openjdk-17-jdk) e as [instruções de instalação do Maven](https://maven.apache.org/install.html).

```bash
sudo apt update
sudo apt install openjdk-17-jdk maven
```

No Debian 12 ou 13, use `sudo apt install default-jdk maven` após `sudo apt update`. Os pacotes padrão instalam o [JDK 17 no Debian 12](https://packages.debian.org/bookworm/default-jdk) e o [JDK 21 no Debian 13](https://packages.debian.org/trixie/default-jdk).

### Conferir a instalação

Confira as versões com os comandos abaixo no PowerShell ou no terminal do Linux.

```sh
java -version
javac -version
mvn -version
```

O Java e o compilador devem mostrar a versão 17 ou superior. Confira também a linha `Java version` na saída do Maven.

## 3. Compilar e gerar o JAR

No PowerShell ou no terminal do Linux, entre na pasta que contém o `pom.xml`. Se você baixou o ZIP, copie o caminho da pasta extraída e use `cd "caminho da pasta"`. Em seguida, execute o comando abaixo.

```sh
mvn verify
```

Na primeira compilação, o Maven precisa de internet para baixar dependências. O comando compila o código, executa os testes e deve terminar com `BUILD SUCCESS`. O arquivo executável fica em `target/MatrixCalculator-1.0-SNAPSHOT.jar`.

## 4. Usar a calculadora

Os comandos abaixo funcionam no PowerShell e no terminal do Linux. Execute-os na mesma pasta do `pom.xml`.

### No navegador

```sh
java -jar target/MatrixCalculator-1.0-SNAPSHOT.jar web
```

1. Deixe o terminal aberto e acesse [http://127.0.0.1:8080](http://127.0.0.1:8080) no navegador.
2. Clique em **Carregar exemplo**, selecione **Determinante** e clique em **Calcular**. O resultado deve ser `10`.
3. Para usar sua própria matriz, ajuste a quantidade de linhas e colunas, preencha as células, selecione a operação e clique em **Calcular**. A grade aceita de 1 a 10 linhas e colunas. Use ponto ou vírgula para os decimais. Para matrizes retangulares, experimente **Transposta**.
4. Para encerrar o servidor, volte ao terminal e pressione `Ctrl+C`.

O servidor funciona offline e fica disponível apenas no computador em que foi iniciado.

### No terminal

Veja as operações disponíveis e experimente o determinante de uma matriz 2 × 2.

```sh
java -jar target/MatrixCalculator-1.0-SNAPSHOT.jar --help
java -jar target/MatrixCalculator-1.0-SNAPSHOT.jar determinante "4 1; 2 3"
```

O determinante é `10.0`. Escreva cada matriz entre aspas, use espaços entre os números de uma linha e ponto e vírgula entre as linhas. Os decimais aceitam ponto ou vírgula.

Para resolver um sistema `AX = B`, passe a matriz de coeficientes e o vetor de termos independentes.

```sh
java -jar target/MatrixCalculator-1.0-SNAPSHOT.jar resolver "4 1; 2 3" "6; 8"
```

O resultado é `1.0` e `2.0`, em linhas separadas.

Para multiplicar cada elemento da matriz por `0,5`, use o comando abaixo.

```sh
java -jar target/MatrixCalculator-1.0-SNAPSHOT.jar escalar "1 2; 3 4" "0,5"
```

## Problemas comuns

- **O Windows está usando um Java antigo.** Rode `Get-Command java` para ver o caminho usado. Para mudar o Java no PowerShell atual, substitua o caminho do exemplo pela pasta do seu JDK e rode novamente os comandos de verificação.

  ```powershell
  $env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-17.0.19.10-hotspot'
  $env:Path = "$env:JAVA_HOME\bin;$env:Path"
  ```

- **O Linux está usando um Java antigo.** Use `sudo update-alternatives --config java` e `sudo update-alternatives --config javac` para selecionar o JDK instalado. Se o Maven ainda mostrar outra versão, aponte `JAVA_HOME` para o JDK selecionado com `export JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")"`.
- **`mvn` não foi encontrado.** No Windows, confirme se a pasta que contém `mvn.cmd` está no `Path` e abra um novo PowerShell. No Linux, confira a instalação do pacote `maven`.
- **O Maven não encontra o `pom.xml` ou o Java não abre o JAR.** Confirme que o terminal está na pasta que contém `pom.xml` e que `mvn verify` terminou com `BUILD SUCCESS`.
- **A porta 8080 já está em uso.** Encerre a instância anterior da calculadora com `Ctrl+C` ou libere a porta se outro aplicativo estiver usando-a. Depois execute o comando `web` novamente.

## Exemplo em Java

A [calculadora de terminal](src/main/java/MatrixCalculator/cli/MatrixCli.java) usa a classe [Matrix](src/main/java/MatrixCalculator/Matrix.java). Os [testes](src/test/java) incluem outros exemplos da biblioteca.

```java
import MatrixCalculator.Matrix;
import MatrixCalculator.analyzer.MatrixAnalyzer;

Matrix a = new Matrix(new double[][] {{4, 1}, {2, 3}});
Matrix b = new Matrix(new double[][] {{6}, {8}});
Matrix x = a.solve(b);

System.out.println(x.get(0, 0)); // 1.0
System.out.println(x.get(1, 0)); // 2.0
System.out.println(a.determinant()); // 10.0
System.out.println(MatrixAnalyzer.analyze(a).isSquare()); // true
```

## API

- `Matrix` oferece soma, subtração, multiplicação matricial e escalar, transposição e normas de Frobenius, 1 e infinito. Os índices começam em zero. O construtor e `getData()` fazem cópias defensivas do array.
- Matrizes quadradas também permitem calcular traço, determinante, inversa e potências inteiras não negativas, além de resolver sistemas `AX = B`.
- Soma, subtração e multiplicação matricial lançam `MatrixDimensionException` para dimensões incompatíveis.
- A fatoração LU usa pivotamento parcial. Um pivô zero durante a fatoração produz determinante zero e lança `SingularMatrixException` em `solve()` ou `inverse()`. Matrizes mal condicionadas podem produzir resultados imprecisos em ponto flutuante.
- `MatrixAnalyzer` identifica propriedades como simetria, diagonalidade e triangularidade usando tolerância absoluta de `1e-11`.
