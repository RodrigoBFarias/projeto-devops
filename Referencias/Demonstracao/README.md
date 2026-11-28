# PDFs de demonstracao

Todos os valores nestes documentos sao ficticios e servem apenas para testar a importacao.

- `Fornecedor_A_01_Formato_A.pdf` e `Fornecedor_A_02_Formato_A.pdf`: mesmo fornecedor e mesmo catalogo; permitem observar aumento, reducao e sem alteracao em Preco KG e Preco Fardo.
- `Fornecedor_B_01_Formato_B.pdf` e `Fornecedor_B_02_Formato_B.pdf`: mesmo fornecedor e mesmo catalogo; permitem comparar Atacado e Varejo entre duas cotacoes.
- Os arquivos B com sufixo `_Corrigido` sao copias com conteudo identificavel para reimportar depois da correcao do parser de precos decimais, sem conflitar com o hash das importacoes anteriores.
- `Fornecedor_A_03_Pendente.pdf`: exemplo de linha com preco zero/incompleto para revisar como pendente.

Cadastre os fornecedores A e B e os produtos internos antes de importar. Envie as duas cotacoes de cada fornecedor na ordem indicada para gerar comparacoes coerentes.
