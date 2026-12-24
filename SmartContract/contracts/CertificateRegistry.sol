// SPDX-License-Identifier: MIT
pragma solidity ^0.8.24;

import "@openzeppelin/contracts/access/Ownable.sol";

/// @title CertificateRegistry
/// @notice Stores certificate hashes issued by approved institutions.
contract CertificateRegistry is Ownable {
    struct Certificate {
        address issuer;
        uint64 issuedAt;
        bool revoked;
        bool exists;
    }

    mapping(address => bool) public approvedIssuers;
    mapping(bytes32 => Certificate) private certificates;

    event IssuerAdded(address indexed issuer);
    event IssuerRemoved(address indexed issuer);
    event CertificateIssued(bytes32 indexed certHash, address indexed issuer, uint64 issuedAt);
    event CertificateRevoked(bytes32 indexed certHash, address indexed issuer);

    error NotApprovedIssuer();
    error NotCertificateIssuer();
    error CertificateAlreadyExists();
    error CertificateNotFound();
    error CertificateAlreadyRevoked();
    error InvalidAddress();

    modifier onlyApprovedIssuer() {
        if (!approvedIssuers[msg.sender]) revert NotApprovedIssuer();
        _;
    }

    constructor() Ownable(msg.sender) {}

    // ---------- Admin ----------

    function addIssuer(address issuer) external onlyOwner {
        if (issuer == address(0)) revert InvalidAddress();
        approvedIssuers[issuer] = true;
        emit IssuerAdded(issuer);
    }

    function removeIssuer(address issuer) external onlyOwner {
        approvedIssuers[issuer] = false;
        emit IssuerRemoved(issuer);
    }

    // ---------- Issuer ----------

    function issueCertificate(bytes32 certHash) external onlyApprovedIssuer {
        if (certificates[certHash].exists) revert CertificateAlreadyExists();

        uint64 nowTs = uint64(block.timestamp);
        certificates[certHash] = Certificate({
            issuer: msg.sender,
            issuedAt: nowTs,
            revoked: false,
            exists: true
        });

        emit CertificateIssued(certHash, msg.sender, nowTs);
    }

    function revokeCertificate(bytes32 certHash) external onlyApprovedIssuer {
        Certificate storage cert = certificates[certHash];
        if (!cert.exists) revert CertificateNotFound();
        if (cert.issuer != msg.sender) revert NotCertificateIssuer();
        if (cert.revoked) revert CertificateAlreadyRevoked();

        cert.revoked = true;
        emit CertificateRevoked(certHash, msg.sender);
    }

    // ---------- Public ----------

    function verifyCertificate(bytes32 certHash)
        external
        view
        returns (bool exists, bool revoked, address issuer, uint64 issuedAt)
    {
        Certificate memory cert = certificates[certHash];
        return (cert.exists, cert.revoked, cert.issuer, cert.issuedAt);
    }
}
