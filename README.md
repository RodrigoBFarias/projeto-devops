# Radar de Compras — UNIESP DevOps

MVP demonstrável para cadastro de produtos e fornecedores, leitura de PDFs de fornecedores, revisão dos itens antes da confirmação e histórico de preços. A aplicação usa Spring Boot 3 / Java 17, PostgreSQL, PDFBox e uma interface web leve servida pelo próprio backend.

## Subir com Docker Compose

Requisitos: Docker Desktop com Compose.

```bash
cp .env.example .env
docker compose up --build
```

Abra [http://localhost:8080](http://localhost:8080). O PostgreSQL fica disponível em `localhost:5432`. Para parar: `docker compose down`; os dados ficam no volume `postgres_data`. Para apagar também os dados da demonstração: `docker compose down -v`.

## Rodar testes

Com Java 17 e Maven 3.9+ instalados:

```bash
mvn test
mvn package
```

Os testes cobrem aumento, redução, igualdade (0,00%), preço novo, preço zero e item sem associação. A CI executa build, testes, cobertura JaCoCo e análise SonarQube Cloud em cada push e Pull Request.

## Ativar SonarQube Cloud na CI

1. Publique este projeto em um repositório GitHub.
2. Entre no [SonarQube Cloud](https://sonarcloud.io/) usando GitHub, conecte sua conta/organização e importe o repositório. A documentação oficial mostra o fluxo de [criação/importação do projeto](https://docs.sonarsource.com/sonarqube-cloud/managing-your-projects/administering-your-projects/setting-up-project).
3. No projeto Sonar, crie um token com permissão para analisar o projeto. No GitHub, abra **Settings → Secrets and variables → Actions** e adicione:
   - **Secret** `SONAR_TOKEN`: o token criado no SonarQube Cloud.
   - **Variable** `SONAR_PROJECT_KEY`: a chave mostrada na página do projeto Sonar.
   - **Variable** `SONAR_ORGANIZATION`: a chave da organização Sonar.
4. Faça `git push` para disparar a pipeline. No GitHub, confira **Actions**; no SonarQube Cloud, abra o projeto para ver a análise.

Não coloque o token no código, no `.env` ou em mensagens. Se o workflow falhar, confira primeiro se as duas variáveis e o segredo existem e se correspondem ao projeto/organização importados.

## Roteiro para apresentação

1. Em **Produtos**, cadastre um produto interno com código, nome e unidade (por exemplo `1076`, `Açúcar de coco`, `KG`).
2. Em **Fornecedores**, cadastre o fornecedor cujo PDF será enviado.
3. Em **Importar PDF**, escolha o fornecedor e envie um arquivo pesquisável. A tela mostra os itens extraídos, permite corrigir descrição, preço, unidade e apresentação e associar cada linha ao produto interno.
4. Clique **Confirmar importação**. Preços válidos recebem `Novo`, `Aumentou`, `Diminuiu` ou `Sem alteração`; itens sem produto associado ou com preço ausente/zero permanecem `Pendente`.
5. Abra **Histórico** para consultar as variações e filtrar por produto, fornecedor ou importação. Enviar novamente o mesmo arquivo para o mesmo fornecedor retorna alerta de duplicidade; fornecedores diferentes podem usar o mesmo PDF.

## PDFs de demonstração

Os PDFs e os valores em `Referencias/Demonstracao/` são fictícios e servem apenas para a apresentação. O parser reconhece o formato A (`Ref. Interna | Produto | Unidade | Preço KG | Preço Fardo`) e o formato B (`Descrição | Atacado | Varejo`), criando comparações separadas por tipo de preço. O código interno, a descrição e a unidade são extraídos separadamente.

- **Formato A:** importe `Fornecedor_A_01_Formato_A.pdf` e depois `Fornecedor_A_02_Formato_A.pdf`, usando o mesmo fornecedor A. O par demonstra aumento, redução e sem alteração.
- **Formato B:** importe `Fornecedor_B_01_Formato_B_Corrigido.pdf` e depois `Fornecedor_B_02_Formato_B_Corrigido.pdf`, usando o mesmo fornecedor B. O par compara Atacado e Varejo.
- **Pendente:** `Fornecedor_A_03_Pendente.pdf` tem preço zero/incompleto e deve permanecer pendente.

Cadastre os produtos internos antes de importar. Revise e confirme cada cotação antes de importar a seguinte; linhas sem produto associado ou com preço ausente/zero permanecem pendentes. PDFs escaneados sem camada de texto precisam de OCR, que não faz parte deste MVP. Produtos ausentes em uma importação não têm seu último preço apagado.

## API principal

- `GET/POST/PUT/DELETE /api/products`
- `GET/POST /api/suppliers`
- `POST /api/imports/preview` (`supplierId` e `file` multipart)
- `GET /api/imports`, `GET /api/imports/{id}`, `POST /api/imports/{id}/confirm`
- `PUT /api/items/{id}`
- `GET /api/history?productId=&supplierId=&importId=`

O backend registra logs estruturados com `import_id` no início, conclusão e falha de leitura. O schema é atualizado automaticamente via JPA para facilitar a execução do MVP; em produção, substitua por migrações versionadas.
