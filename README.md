# Protótipo de Microserviços - Marketplace de Vendas

Este repositório contém o protótipo não-funcional da arquitetura de microserviços para o projeto de Marketplace.

O objetivo é demonstrar a orquestração e a comunicação entre os serviços principais usando Docker Compose.

## Arquitetura do Protótipo

- **API Gateway (`Nginx`):** Ponto de entrada que roteia as requisições para os serviços internos.
- **Ad Service:** Serviço responsável pelo gerenciamento de anúncios.
- **Order Service:** Serviço responsável pelo gerenciamento de pedidos.
- **Event Bus (`RabbitMQ`):** Sistema de mensageria para comunicação assíncrona entre serviços.

## Pré-requisitos

- [Docker](https://www.docker.com/get-started)
- [Docker Compose](https://docs.docker.com/compose/install/)

## Como Executar

1.  Clone este repositório.
2.  Certifique-se de que os arquivos `docker-compose.yml` e `nginx.conf` estão na raiz do projeto.
3.  Abra um terminal na raiz do projeto e execute o seguinte comando para construir e iniciar os containers em segundo plano:

    ```bash
    docker-compose up -d
    ```

4.  Para verificar se os containers estão em execução, use o comando:

    ```bash
    docker-compose ps
    ```

    Você deverá ver o status `Up` para os quatro serviços: `api-gateway`, `ad-service`, `order-service` e `event-bus`.

## Verificando o Funcionamento

- **API Gateway:** Acesse `http://localhost:8080/health` no seu navegador. Você deve receber a mensagem "API Gateway is healthy".
- **RabbitMQ Management:** Acesse `http://localhost:15672` para ver a interface de gerenciamento do RabbitMQ (login padrão: `guest`/`guest`).

## Para Parar a Execução

Para parar e remover os containers, execute:

```bash
docker-compose down