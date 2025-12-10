package com.example.fido2demo.repository;

import com.example.fido2demo.model.Credential;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CredentialRepository extends JpaRepository<Credential, Long> {
    
    Optional<Credential> findByCredentialId(String credentialId);
    
    List<Credential> findByUserHandle(String userHandle);
    
    List<Credential> findByUsername(String username);
    
    List<Credential> findByAaguid(String aaguid);
    
    List<Credential> findByDiscoverableTrue();
    
    @Query("SELECT c FROM Credential c WHERE c.aaguid = ?1 AND c.discoverable = true")
    List<Credential> findDiscoverableByAaguid(String aaguid);
    
    void deleteByCredentialId(String credentialId);
}