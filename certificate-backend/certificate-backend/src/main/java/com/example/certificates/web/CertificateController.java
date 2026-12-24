package com.example.certificates.web;

import com.example.certificates.dto.Dtos.AddIssuerRequest;
import com.example.certificates.dto.Dtos.IssueResponse;
import com.example.certificates.dto.Dtos.TxResult;
import com.example.certificates.dto.Dtos.VerifyResponse;
import com.example.certificates.service.CertificateService;
import com.example.certificates.util.HashUtil;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/api")
public class CertificateController {

    private final CertificateService service;

    public CertificateController(CertificateService service) {
        this.service = service;
    }

    /** Issuer: upload a certificate PDF, its SHA-256 hash is recorded on-chain. */
    @PostMapping(value = "/certificates/issue", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public IssueResponse issue(@RequestParam("file") MultipartFile file) throws IOException {
        byte[] hash = hashOf(file);
        TxResult tx = service.issue(hash);
        return new IssueResponse(HashUtil.toHex(hash), tx.txHash(), tx.blockNumber());
    }

    /** Public: upload a PDF and see if it matches an issued certificate. */
    @PostMapping(value = "/certificates/verify", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public VerifyResponse verifyFile(@RequestParam("file") MultipartFile file) throws IOException {
        return service.verify(hashOf(file));
    }

    /** Public: verify by hash instead of uploading the file. */
    @GetMapping("/certificates/{hash}")
    public VerifyResponse verifyHash(@PathVariable String hash) {
        return service.verify(HashUtil.parseHash(hash));
    }

    /** Issuer: revoke a certificate they issued. */
    @PostMapping("/certificates/{hash}/revoke")
    public TxResult revoke(@PathVariable String hash) {
        return service.revoke(HashUtil.parseHash(hash));
    }

    /** Admin: approve an institution's wallet address as an issuer. */
    @PostMapping("/admin/issuers")
    public TxResult addIssuer(@Valid @RequestBody AddIssuerRequest request) {
        return service.addIssuer(request.address());
    }

    private static byte[] hashOf(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Please upload a non-empty file");
        }
        return HashUtil.sha256(file.getBytes());
    }
}
