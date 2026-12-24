# Certificate Backend (Spring Boot + web3j)

REST API that hashes uploaded certificate PDFs (SHA-256) and records / verifies the hash
on the `CertificateRegistry` smart contract.

## Requirements
- Java 17+ (`java -version`)
- Maven 3.9+ (`mvn -v`)
- The Hardhat project running a local chain with the contract deployed

## 1. Start the chain and deploy (in the Hardhat project folder)
Window 1:  `npx hardhat node`
Window 2:  `npx hardhat run scripts/deploy.js --network localhost`

Put the printed contract address in `src/main/resources/application.yml`
(`chain.contract-address`), or set the env var `CHAIN_CONTRACT_ADDRESS`.

## 2. Run the backend
    mvn spring-boot:run

Runs on http://localhost:8080. Run the unit test with `mvn test`.

## 3. Try it (PowerShell: use curl.exe, not curl)

Approve the issuer (Hardhat Account #1) once per fresh chain:

    curl.exe -X POST http://localhost:8080/api/admin/issuers -H "Content-Type: application/json" -d "{\"address\":\"0x70997970C51812dc3A010C7d01b50e0d17dc79C8\"}"

Issue a certificate:

    curl.exe -X POST -F "file=@certificate.pdf" http://localhost:8080/api/certificates/issue

Verify by uploading the file (status is VALID, REVOKED or NOT_FOUND):

    curl.exe -X POST -F "file=@certificate.pdf" http://localhost:8080/api/certificates/verify

Verify by hash:

    curl.exe http://localhost:8080/api/certificates/0x<64-hex-chars>

Revoke:

    curl.exe -X POST http://localhost:8080/api/certificates/0x<64-hex-chars>/revoke

## Config (application.yml / environment variables)
| Property | Env var | Default |
|---|---|---|
| chain.rpc-url | CHAIN_RPC_URL | http://127.0.0.1:8545 |
| chain.chain-id | CHAIN_ID | 31337 (Sepolia: 11155111) |
| chain.contract-address | CHAIN_CONTRACT_ADDRESS | your local deployment |
| chain.admin-private-key | CHAIN_ADMIN_PRIVATE_KEY | Hardhat Account #0 (public test key) |
| chain.issuer-private-key | CHAIN_ISSUER_PRIVATE_KEY | Hardhat Account #1 (public test key) |

The default keys are Hardhat's well-known public test keys. Never use them, or any real key, in
committed config. For Sepolia, set the env vars instead.

## Not included yet
Database (student/course details), login/authentication for issuer and admin endpoints, and a frontend.
