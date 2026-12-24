const { expect } = require("chai");
const { ethers } = require("hardhat");
const { loadFixture } = require("@nomicfoundation/hardhat-toolbox/network-helpers");
const { anyValue } = require("@nomicfoundation/hardhat-chai-matchers/withArgs");

describe("CertificateRegistry", function () {
  async function deployFixture() {
    const [owner, issuer, otherIssuer, stranger] = await ethers.getSigners();
    const registry = await ethers.deployContract("CertificateRegistry");
    await registry.addIssuer(issuer.address);

    const certHash = ethers.sha256(ethers.toUtf8Bytes("certificate-1.pdf contents"));
    return { registry, owner, issuer, otherIssuer, stranger, certHash };
  }

  describe("Issuer management", function () {
    it("sets the deployer as owner", async function () {
      const { registry, owner } = await loadFixture(deployFixture);
      expect(await registry.owner()).to.equal(owner.address);
    });

    it("lets the owner add and remove issuers", async function () {
      const { registry, otherIssuer } = await loadFixture(deployFixture);
      await expect(registry.addIssuer(otherIssuer.address))
        .to.emit(registry, "IssuerAdded")
        .withArgs(otherIssuer.address);
      expect(await registry.approvedIssuers(otherIssuer.address)).to.equal(true);

      await registry.removeIssuer(otherIssuer.address);
      expect(await registry.approvedIssuers(otherIssuer.address)).to.equal(false);
    });

    it("rejects non-owners managing issuers", async function () {
      const { registry, stranger } = await loadFixture(deployFixture);
      await expect(
        registry.connect(stranger).addIssuer(stranger.address)
      ).to.be.revertedWithCustomError(registry, "OwnableUnauthorizedAccount");
    });

    it("rejects the zero address", async function () {
      const { registry } = await loadFixture(deployFixture);
      await expect(registry.addIssuer(ethers.ZeroAddress)).to.be.revertedWithCustomError(
        registry,
        "InvalidAddress"
      );
    });
  });

  describe("Issuing", function () {
    it("lets an approved issuer issue a certificate", async function () {
      const { registry, issuer, certHash } = await loadFixture(deployFixture);
      await expect(registry.connect(issuer).issueCertificate(certHash))
        .to.emit(registry, "CertificateIssued")
        .withArgs(certHash, issuer.address, anyValue);

      const [exists, revoked, certIssuer, issuedAt] = await registry.verifyCertificate(certHash);
      expect(exists).to.equal(true);
      expect(revoked).to.equal(false);
      expect(certIssuer).to.equal(issuer.address);
      expect(issuedAt).to.be.gt(0);
    });

    it("rejects unapproved issuers", async function () {
      const { registry, stranger, certHash } = await loadFixture(deployFixture);
      await expect(
        registry.connect(stranger).issueCertificate(certHash)
      ).to.be.revertedWithCustomError(registry, "NotApprovedIssuer");
    });

    it("rejects duplicate certificates", async function () {
      const { registry, issuer, certHash } = await loadFixture(deployFixture);
      await registry.connect(issuer).issueCertificate(certHash);
      await expect(
        registry.connect(issuer).issueCertificate(certHash)
      ).to.be.revertedWithCustomError(registry, "CertificateAlreadyExists");
    });
  });

  describe("Revoking", function () {
    it("lets the original issuer revoke", async function () {
      const { registry, issuer, certHash } = await loadFixture(deployFixture);
      await registry.connect(issuer).issueCertificate(certHash);

      await expect(registry.connect(issuer).revokeCertificate(certHash))
        .to.emit(registry, "CertificateRevoked")
        .withArgs(certHash, issuer.address);

      const [, revoked] = await registry.verifyCertificate(certHash);
      expect(revoked).to.equal(true);
    });

    it("rejects revocation by a different approved issuer", async function () {
      const { registry, issuer, otherIssuer, certHash } = await loadFixture(deployFixture);
      await registry.addIssuer(otherIssuer.address);
      await registry.connect(issuer).issueCertificate(certHash);

      await expect(
        registry.connect(otherIssuer).revokeCertificate(certHash)
      ).to.be.revertedWithCustomError(registry, "NotCertificateIssuer");
    });

    it("rejects revoking an unknown certificate", async function () {
      const { registry, issuer, certHash } = await loadFixture(deployFixture);
      await expect(
        registry.connect(issuer).revokeCertificate(certHash)
      ).to.be.revertedWithCustomError(registry, "CertificateNotFound");
    });

    it("rejects revoking twice", async function () {
      const { registry, issuer, certHash } = await loadFixture(deployFixture);
      await registry.connect(issuer).issueCertificate(certHash);
      await registry.connect(issuer).revokeCertificate(certHash);
      await expect(
        registry.connect(issuer).revokeCertificate(certHash)
      ).to.be.revertedWithCustomError(registry, "CertificateAlreadyRevoked");
    });
  });

  describe("Verifying", function () {
    it("reports unknown hashes as not existing", async function () {
      const { registry } = await loadFixture(deployFixture);
      const unknown = ethers.sha256(ethers.toUtf8Bytes("never issued"));
      const [exists] = await registry.verifyCertificate(unknown);
      expect(exists).to.equal(false);
    });

    it("treats a tampered file as not found", async function () {
      const { registry, issuer, certHash } = await loadFixture(deployFixture);
      await registry.connect(issuer).issueCertificate(certHash);
      const tampered = ethers.sha256(ethers.toUtf8Bytes("certificate-1.pdf contents (edited)"));
      const [exists] = await registry.verifyCertificate(tampered);
      expect(exists).to.equal(false);
    });
  });
});
