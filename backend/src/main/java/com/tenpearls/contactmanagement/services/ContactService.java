package com.tenpearls.contactmanagement.services;

import com.tenpearls.contactmanagement.model.Contact;
import com.tenpearls.contactmanagement.model.ContactEmail;
import com.tenpearls.contactmanagement.model.ContactPhone;
import com.tenpearls.contactmanagement.repository.ContactsRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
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
        return contactsRepository.findByIdAndUserId(id, userId)
                .map(this::reconcileWithScalars);
    }

    public Contact updateContact(Contact existingContact) {
        return contactsRepository.save(existingContact);
    }

    public void deleteContact(Contact contact) {
        contactsRepository.delete(contact);
    }

    public Page<Contact> getAllContactsByUserId(Long userId, Pageable pageable) {
        return contactsRepository.findAllByUserId(userId, pageable)
                .map(this::reconcileWithScalars);
    }

    public List<Contact> getAllContactsByUserId(Long userId) {
        return contactsRepository.findAllByUserIdOrderByIdAsc(userId).stream()
                .map(this::reconcileWithScalars)
                .toList();
    }

    public List<String> getAllPhonesByUserId(Long userId) {
        return contactsRepository.findAllPhonesByUserId(userId);
    }

    public List<Contact> createContacts(List<Contact> contacts) {
        return contactsRepository.saveAll(contacts);
    }

    public long countByUserId(Long userId) {
        return contactsRepository.countByUserId(userId);
    }

    @Transactional
    public int deleteAllContactsByUserId(Long userId) {
        return contactsRepository.deleteAllByUserId(userId);
    }

    /**
     * Reconciles scalar fields (name, email, phone) with enriched fields (firstName, lastName,
     * emails, phones) in case a legacy/rollback writer updated only the scalar columns.
     */
    public Contact reconcileWithScalars(Contact contact) {
        if (contact == null) {
            return null;
        }

        String scalarName = contact.getName() != null ? contact.getName().trim() : null;
        String firstName = contact.getFirstName() != null ? contact.getFirstName().trim() : null;
        String lastName = contact.getLastName() != null ? contact.getLastName().trim() : null;
        if (firstName != null && firstName.isEmpty()) firstName = null;
        if (lastName != null && lastName.isEmpty()) lastName = null;

        if (scalarName != null && !scalarName.isEmpty() && (firstName != null || lastName != null)) {
            String joined = ((firstName != null ? firstName : "") + " " + (lastName != null ? lastName : "")).trim();
            if (!scalarName.equals(joined)) {
                int spaceIndex = scalarName.indexOf(' ');
                String inferredFirst = spaceIndex > 0 ? scalarName.substring(0, spaceIndex).trim() : scalarName;
                String inferredLast = spaceIndex > 0 ? scalarName.substring(spaceIndex + 1).trim() : null;
                if (inferredLast != null && inferredLast.isEmpty()) inferredLast = null;
                if (inferredFirst.length() <= 50 && (inferredLast == null || inferredLast.length() <= 50)) {
                    contact.setFirstName(inferredFirst);
                    contact.setLastName(inferredLast);
                } else {
                    contact.setFirstName(null);
                    contact.setLastName(null);
                }
            }
        }

        String scalarEmail = contact.getEmail() != null ? contact.getEmail().trim() : null;
        if (scalarEmail != null && !scalarEmail.isEmpty()
                && contact.getEmails() != null && !contact.getEmails().isEmpty()) {
            ContactEmail firstEmail = contact.getEmails().get(0);
            if (firstEmail != null && !scalarEmail.equals(firstEmail.getEmail())) {
                List<ContactEmail> reconciledEmails = new ArrayList<>(contact.getEmails());
                reconciledEmails.set(0, new ContactEmail(
                        firstEmail.getLabel() != null ? firstEmail.getLabel() : "Personal",
                        scalarEmail));
                contact.setEmails(reconciledEmails);
            }
        }

        String scalarPhone = contact.getPhone() != null ? contact.getPhone().trim() : null;
        if (scalarPhone != null && !scalarPhone.isEmpty()
                && contact.getPhones() != null && !contact.getPhones().isEmpty()) {
            ContactPhone firstPhone = contact.getPhones().get(0);
            if (firstPhone != null && !scalarPhone.equals(firstPhone.getPhone())) {
                List<ContactPhone> reconciledPhones = new ArrayList<>(contact.getPhones());
                reconciledPhones.set(0, new ContactPhone(
                        firstPhone.getLabel() != null ? firstPhone.getLabel() : "Personal",
                        scalarPhone));
                contact.setPhones(reconciledPhones);
            }
        }

        return contact;
    }
}
