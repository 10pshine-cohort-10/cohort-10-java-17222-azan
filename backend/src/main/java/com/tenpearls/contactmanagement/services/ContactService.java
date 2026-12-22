package com.tenpearls.contactmanagement.services;

import com.tenpearls.contactmanagement.model.Contact;
import com.tenpearls.contactmanagement.repository.ContactsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class ContactService {

    private final ContactsRepository contactsRepository;

    public ContactService(ContactsRepository contactsRepository) {
        this.contactsRepository = contactsRepository;
    }

    public Contact createContact(Contact contact) {
        return contactsRepository.save(contact);
    }

    public Optional<Contact> findByUserIdAndPhone(Long userId, String phone) {
        return contactsRepository.findByUserIdAndPhone(userId, phone);
    }

    public Optional<Contact> findByIdAndUserId(Long id, Long userId) {
        return contactsRepository.findByIdAndUserId(id, userId);
    }

    public Contact updateContact(Contact existingContact) {
        return contactsRepository.save(existingContact);
    }

    public void deleteContact(Contact contact) {
        contactsRepository.delete(contact);
    }

    public List<Contact> getAllContactsByUserId(Long userId) {
        return contactsRepository.findAllByUserId(userId);
    }

    @Transactional
    public int deleteAllContactsByUserId(Long userId) {
        return contactsRepository.deleteAllByUserId(userId);
    }
}
