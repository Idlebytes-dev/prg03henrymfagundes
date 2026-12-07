# Retrospectiva - Atividade 14

`password`, `cpf`, `birthDay`, `gender` e `phoneNumber` não devem aparecer na listagem: a senha é confidencial e esses dados pessoais não são necessários para identificar o usuário nessa tela.
`id`, `perfilAtivo` e `perfis` também ficam fora; o futuro DTO de listagem deve transportar somente `name`, `login`, `email` e `status`, sem expor a Entity inteira.

## Segundo checkpoint

- Removi o setter público do ID e deixei a geração com o Hibernate.
- Passei a conferir o formato e os dígitos verificadores do CPF, além de validar datas de nascimento.
- Removi o getter da senha e passei a armazenar hashes com salt nos cadastros e nas trocas de senha.
- Revendo o projeto da Luara, observei como uma cópia defensiva protege as coleções do domínio.
- Revendo o projeto da Edinaize, observei como verificar a ausência de gravação torna um teste de validação mais preciso.
