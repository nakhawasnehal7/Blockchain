package com.example.certificates.service;

import com.example.certificates.config.ChainProperties;
import com.example.certificates.dto.Dtos.TxResult;
import com.example.certificates.dto.Dtos.VerifyResponse;
import com.example.certificates.util.HashUtil;
import org.springframework.stereotype.Service;
import org.web3j.abi.FunctionEncoder;
import org.web3j.abi.FunctionReturnDecoder;
import org.web3j.abi.TypeReference;
import org.web3j.abi.datatypes.Address;
import org.web3j.abi.datatypes.Bool;
import org.web3j.abi.datatypes.Function;
import org.web3j.abi.datatypes.Type;
import org.web3j.abi.datatypes.generated.Bytes32;
import org.web3j.abi.datatypes.generated.Uint64;
import org.web3j.crypto.Credentials;
import org.web3j.crypto.Hash;
import org.web3j.crypto.WalletUtils;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameterName;
import org.web3j.protocol.core.methods.request.Transaction;
import org.web3j.protocol.core.methods.response.EthCall;
import org.web3j.protocol.core.methods.response.EthSendTransaction;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.tx.RawTransactionManager;
import org.web3j.tx.response.PollingTransactionReceiptProcessor;

import java.math.BigInteger;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Talks to the CertificateRegistry contract using web3j's ABI encoder directly,
 * so no generated wrapper class is needed.
 */
@Service
public class CertificateService {

    private static final BigInteger GAS_LIMIT = BigInteger.valueOf(300_000);

    /** Custom error selectors (first 4 bytes of keccak256 of the signature) -> readable names. */
    private static final Map<String, String> ERRORS = new HashMap<>();

    static {
        for (String sig : new String[]{
                "NotApprovedIssuer()",
                "NotCertificateIssuer()",
                "CertificateAlreadyExists()",
                "CertificateNotFound()",
                "CertificateAlreadyRevoked()",
                "InvalidAddress()",
                "OwnableUnauthorizedAccount(address)"}) {
            ERRORS.put(Hash.sha3String(sig).substring(0, 10).toLowerCase(), sig.replaceAll("\\(.*\\)", ""));
        }
    }

    private final Web3j web3j;
    private final ChainProperties props;
    private final Credentials admin;
    private final Credentials issuer;

    public CertificateService(Web3j web3j, ChainProperties props) {
        this.web3j = web3j;
        this.props = props;
        this.admin = Credentials.create(props.adminPrivateKey());
        this.issuer = Credentials.create(props.issuerPrivateKey());
    }

    // ---------- Write operations ----------

    public TxResult issue(byte[] hash) {
        return send(issuer, hashFunction("issueCertificate", hash));
    }

    public TxResult revoke(byte[] hash) {
        return send(issuer, hashFunction("revokeCertificate", hash));
    }

    public TxResult addIssuer(String address) {
        if (!WalletUtils.isValidAddress(address)) {
            throw new IllegalArgumentException("Invalid Ethereum address");
        }
        Function fn = new Function("addIssuer", List.<Type>of(new Address(address)), Collections.emptyList());
        return send(admin, fn);
    }

    // ---------- Read operation ----------

    public VerifyResponse verify(byte[] hash) {
        Function fn = new Function(
                "verifyCertificate",
                List.<Type>of(new Bytes32(hash)),
                List.<TypeReference<?>>of(
                        new TypeReference<Bool>() {
                        },
                        new TypeReference<Bool>() {
                        },
                        new TypeReference<Address>() {
                        },
                        new TypeReference<Uint64>() {
                        }));
        try {
            EthCall call = web3j.ethCall(
                    Transaction.createEthCallTransaction(null, props.contractAddress(), FunctionEncoder.encode(fn)),
                    DefaultBlockParameterName.LATEST).send();
            if (call.hasError()) {
                throw new ContractException("Node error: " + call.getError().getMessage());
            }
            List<Type> out = FunctionReturnDecoder.decode(call.getValue(), fn.getOutputParameters());
            if (out.size() != 4) {
                throw new ContractException("Unexpected response. Is the contract address correct and deployed?");
            }
            boolean exists = (Boolean) out.get(0).getValue();
            boolean revoked = (Boolean) out.get(1).getValue();
            String certIssuer = (String) out.get(2).getValue();
            BigInteger issuedAt = (BigInteger) out.get(3).getValue();

            String status = !exists ? "NOT_FOUND" : revoked ? "REVOKED" : "VALID";
            return new VerifyResponse(
                    HashUtil.toHex(hash),
                    status,
                    exists,
                    revoked,
                    exists ? certIssuer : null,
                    exists ? Instant.ofEpochSecond(issuedAt.longValue()) : null);
        } catch (ContractException e) {
            throw e;
        } catch (Exception e) {
            throw new ContractException("Could not read from the blockchain: " + e.getMessage(), e);
        }
    }

    // ---------- Internals ----------

    private static Function hashFunction(String name, byte[] hash) {
        return new Function(name, List.<Type>of(new Bytes32(hash)), Collections.emptyList());
    }

    private TxResult send(Credentials signer, Function fn) {
        String data = FunctionEncoder.encode(fn);
        simulate(signer.getAddress(), data); // fail fast with a readable reason

        try {
            BigInteger gasPrice = web3j.ethGasPrice().send().getGasPrice().multiply(BigInteger.TWO);
            RawTransactionManager txManager = new RawTransactionManager(web3j, signer, props.chainId());

            EthSendTransaction sent = txManager.sendTransaction(
                    gasPrice, GAS_LIMIT, props.contractAddress(), data, BigInteger.ZERO);
            if (sent.hasError()) {
                throw new ContractException("Node rejected the transaction: " + sent.getError().getMessage());
            }

            TransactionReceipt receipt = new PollingTransactionReceiptProcessor(web3j, 1000, 30)
                    .waitForTransactionReceipt(sent.getTransactionHash());
            if (!receipt.isStatusOK()) {
                throw new ContractException("Transaction failed on-chain: " + receipt.getTransactionHash());
            }
            return new TxResult(receipt.getTransactionHash(), receipt.getBlockNumber().longValue());
        } catch (ContractException e) {
            throw e;
        } catch (Exception e) {
            throw new ContractException("Blockchain call failed: " + e.getMessage(), e);
        }
    }

    /** Dry-run the call (eth_call) so reverts come back as a clear message instead of a failed tx. */
    private void simulate(String from, String data) {
        try {
            EthCall call = web3j.ethCall(
                    Transaction.createEthCallTransaction(from, props.contractAddress(), data),
                    DefaultBlockParameterName.LATEST).send();
            if (call.hasError() || call.isReverted()) {
                throw new ContractException(decodeRevert(call));
            }
        } catch (ContractException e) {
            throw e;
        } catch (Exception e) {
            throw new ContractException("Could not reach the blockchain node: " + e.getMessage(), e);
        }
    }

    private String decodeRevert(EthCall call) {
        try {
            String raw = null;
            if (call.hasError() && call.getError().getData() != null) {
                raw = call.getError().getData();
            } else if (call.getValue() != null) {
                raw = call.getValue();
            }
            if (raw != null) {
                raw = raw.replace("\"", "");
                if (raw.length() >= 10) {
                    String name = ERRORS.get(raw.substring(0, 10).toLowerCase());
                    if (name != null) {
                        return name;
                    }
                }
            }
            if (call.getRevertReason() != null) {
                return call.getRevertReason();
            }
            if (call.hasError()) {
                return call.getError().getMessage();
            }
        } catch (Exception ignored) {
            // fall through to generic message
        }
        return "Transaction would revert";
    }
}
