
import api from "./api";

// Get all contacts with pagination
export const getAllContacts = async (page = 0, size = 50) => {
    const response = await api.get(
        `/api/contact/getAll?page=${page}&size=${size}`
    );

    return response.data;
};

// Create a new contact
export const createContact = async (contactData) => {
    const response = await api.post(
        "/api/contact/create",
        contactData
    );

    return response.data;
};

// Update an existing contact
export const updateContact = async (id, contactData) => {
    const response = await api.put(
        `/api/contact/update/${id}`,
        contactData
    );

    return response.data;
};

// Delete contact by ID
export const deleteContact = async (id) => {
    const response = await api.delete(
        `/api/contact/delete/${id}`
    );

    return response.data;
};

// Delete all contacts
export const deleteAllContacts = async () => {
    const response = await api.delete(
        "/api/contact/delete-all"
    );

    return response.data;
};

// Export contacts as CSV blob
export const exportContactsCsv = async () => {
    const response = await api.get("/api/contact/export", {
        responseType: "blob",
    });

    return response.data;
};

// Import contacts from CSV file
export const importContactsCsv = async (file) => {
    const formData = new FormData();
    formData.append("file", file);

    const response = await api.post("/api/contact/import", formData, {
        headers: {
            "Content-Type": "multipart/form-data",
        },
    });

    return response.data;
};
