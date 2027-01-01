
import { useCallback, useEffect, useRef, useState } from "react";
import { toast } from "sonner";

import Navbar from "../../layout/Navbar";
import ContactTable from "../../components/contacts/ContactTable";
import ContactModal from "../../components/contacts/ContactModal";
import ContactProfileModal from "../../components/contacts/ContactProfileModal";
import DeleteConfirmDialog from "../../components/contacts/DeleteConfirmDialog";

import {
    getAllContacts,
    createContact,
    updateContact,
    deleteContact,
    exportContactsCsv,
    importContactsCsv,
} from "../../Services/ContactService";

const PAGE_SIZE_OPTIONS = [10, 25, 50];

const EMPTY_PAGINATION = {
    totalElements: 0,
    totalPages: 0,
    numberOfElements: 0,
    first: true,
    last: true,
    hasNext: false,
    hasPrevious: false,
    empty: true,
};

function Contacts() {
    const [contacts, setContacts] = useState([]);
    const [page, setPage] = useState(0);
    const [pageSize, setPageSize] = useState(10);
    const [pagination, setPagination] = useState(EMPTY_PAGINATION);

    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [searchQuery, setSearchQuery] = useState("");

    const [isModalOpen, setIsModalOpen] = useState(false);
    const [selectedContact, setSelectedContact] = useState(null);
    const [saving, setSaving] = useState(false);
    const [profileContact, setProfileContact] = useState(null);
    const modalSessionRef = useRef(0);

    const [contactToDelete, setContactToDelete] = useState(null);
    const [deleting, setDeleting] = useState(false);

    const [exporting, setExporting] = useState(false);
    const [importing, setImporting] = useState(false);
    const fileInputRef = useRef(null);

    const applyPageResponse = (data) => {
        const list = data.contacts || [];
        setContacts(list);
        setPagination({
            totalElements: data.totalElements ?? list.length,
            totalPages: data.totalPages ?? (list.length > 0 ? 1 : 0),
            numberOfElements: data.numberOfElements ?? list.length,
            first: data.first ?? (data.page ?? 0) === 0,
            last: data.last ?? true,
            hasNext: data.hasNext ?? false,
            hasPrevious: data.hasPrevious ?? (data.page ?? 0) > 0,
            empty: data.empty ?? list.length === 0,
        });
    };

    // Fetch contacts from backend
    const fetchContacts = useCallback(async (targetPage = page, targetSize = pageSize) => {
        try {
            setLoading(true);
            setError("");

            const data = await getAllContacts(targetPage, targetSize);
            applyPageResponse(data);
        } catch (err) {
            setError("Unable to load contacts. Please try again.");
            console.error(err);
        } finally {
            setLoading(false);
        }
    }, [page, pageSize]);

    useEffect(() => {
        let active = true;

        getAllContacts(page, pageSize)
            .then((data) => {
                if (active) {
                    setError("");
                    applyPageResponse(data);
                }
            })
            .catch((err) => {
                if (active) {
                    setError("Unable to load contacts. Please try again.");
                }
                console.error(err);
            })
            .finally(() => {
                if (active) {
                    setLoading(false);
                }
            });

        return () => {
            active = false;
        };
    }, [page, pageSize]);

    // Open Add Contact modal
    const handleAdd = () => {
        if (saving) return;
        modalSessionRef.current += 1;
        setSelectedContact(null);
        setIsModalOpen(true);
    };

    // Open Edit Contact modal
    const handleEdit = (contact) => {
        if (saving) return;
        modalSessionRef.current += 1;
        setSelectedContact(contact);
        setIsModalOpen(true);
    };

    const handleCloseModal = () => {
        if (saving) return;
        modalSessionRef.current += 1;
        setIsModalOpen(false);
        setSelectedContact(null);
    };

    // Create or Update contact
    const handleSave = async (formData) => {
        const sessionId = modalSessionRef.current;
        const targetContact = selectedContact;

        try {
            setSaving(true);
            if (targetContact) {
                await updateContact(targetContact.id, formData);
            } else {
                await createContact(formData);
            }

            if (modalSessionRef.current === sessionId) {
                modalSessionRef.current += 1;
                setIsModalOpen(false);
                setSelectedContact(null);
            }

            await fetchContacts(page, pageSize);
        } catch (err) {
            console.error("Save contact error:", err);
            setError(
                err.response?.data?.message || "Unable to save contact."
            );
        } finally {
            setSaving(false);
        }
    };

    // Delete contact
    const handleDelete = async () => {
        if (!contactToDelete) return;

        try {
            setDeleting(true);

            await deleteContact(contactToDelete.id);

            setContactToDelete(null);

            const nextPage = contacts.length === 1 && page > 0 ? page - 1 : page;
            if (nextPage !== page) {
                setLoading(true);
                setPage(nextPage);
            } else {
                await fetchContacts(page, pageSize);
            }
        } catch (err) {
            console.error("Delete contact error:", err);
            setError(
                err.response?.data?.message || "Unable to delete contact."
            );
        } finally {
            setDeleting(false);
        }
    };

    // Export CSV
    const handleExportCsv = async () => {
        if (exporting) return;
        try {
            setExporting(true);
            setError("");
            const blob = await exportContactsCsv();
            const url = window.URL.createObjectURL(blob);
            const link = document.createElement("a");
            link.href = url;
            link.download = "contacts.csv";
            document.body.appendChild(link);
            link.click();
            link.remove();
            window.URL.revokeObjectURL(url);
            toast.success("Contacts exported to CSV");
        } catch (err) {
            console.error("Export CSV error:", err);
            let message = "Unable to export contacts.";
            if (err.response?.data instanceof Blob) {
                try {
                    const parsed = JSON.parse(await err.response.data.text());
                    if (parsed?.message) message = parsed.message;
                } catch {
                    // Keep fallback message
                }
            } else if (err.response?.data?.message) {
                message = err.response.data.message;
            }
            setError(message);
            toast.error(message);
        } finally {
            setExporting(false);
        }
    };

    // Import CSV
    const handleImportFileChange = async (event) => {
        const file = event.target.files?.[0];
        event.target.value = "";
        if (!file || importing) return;

        try {
            setImporting(true);
            setError("");
            const result = await importContactsCsv(file);
            const imported = result.importedCount ?? 0;
            const skipped = result.skippedCount ?? 0;

            if (skipped > 0) {
                const firstError = result.errors?.[0];
                const detail = firstError
                    ? ` (e.g. row ${firstError.row}: ${firstError.message})`
                    : "";
                toast.warning(`Imported ${imported}, skipped ${skipped}${detail}`);
            } else {
                toast.success(result.message || `Imported ${imported} contact(s)`);
            }

            if (page !== 0) {
                setLoading(true);
                setPage(0);
            } else {
                await fetchContacts(0, pageSize);
            }
        } catch (err) {
            console.error("Import CSV error:", err);
            const message = err.response?.data?.message || "Unable to import contacts CSV.";
            setError(message);
            toast.error(message);
        } finally {
            setImporting(false);
        }
    };

    const handlePageChange = (nextPage) => {
        if (nextPage < 0 || nextPage >= pagination.totalPages || nextPage === page || loading) {
            return;
        }
        setLoading(true);
        setPage(nextPage);
    };

    const handlePageSizeChange = (e) => {
        const nextSize = Number(e.target.value);
        setLoading(true);
        setPageSize(nextSize);
        setPage(0);
    };

    const normalizedQuery = searchQuery.trim().toLowerCase();
    const filteredContacts = normalizedQuery
        ? contacts.filter((contact) => {
              const fields = [
                  contact.name,
                  contact.firstName,
                  contact.lastName,
                  contact.title,
                  contact.email,
                  contact.phone,
                  contact.address,
                  ...(contact.emails || []).map((e) => e.email),
                  ...(contact.phones || []).map((p) => p.phone),
              ];
              return fields
                  .filter(Boolean)
                  .some((field) => field.toLowerCase().includes(normalizedQuery));
          })
        : contacts;

    const rangeStart = pagination.totalElements === 0 ? 0 : page * pageSize + 1;
    const rangeEnd = pagination.totalElements === 0
        ? 0
        : page * pageSize + pagination.numberOfElements;

    return (
        <div className="min-h-screen bg-slate-50 text-slate-800 flex flex-col">
            <Navbar />

            <main className="max-w-5xl w-full mx-auto px-4 py-8">
                <div className="mb-6 flex flex-col gap-4">
                    <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
                        <div>
                            <h1 className="text-2xl font-bold">My Contacts</h1>
                            <p className="text-gray-500">
                                Manage your contacts in one place.
                            </p>
                        </div>

                        <div className="flex flex-wrap items-center gap-2">
                            <input
                                ref={fileInputRef}
                                type="file"
                                accept=".csv,text/csv"
                                onChange={handleImportFileChange}
                                className="hidden"
                                aria-label="Import contacts CSV file"
                            />
                            <button
                                type="button"
                                onClick={() => fileInputRef.current?.click()}
                                disabled={importing}
                                className="whitespace-nowrap rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-50 cursor-pointer"
                            >
                                {importing ? "Importing..." : "Import CSV"}
                            </button>
                            <button
                                type="button"
                                onClick={handleExportCsv}
                                disabled={exporting || pagination.totalElements === 0}
                                className="whitespace-nowrap rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-50 cursor-pointer"
                            >
                                {exporting ? "Exporting..." : "Export CSV"}
                            </button>
                            <button
                                type="button"
                                onClick={handleAdd}
                                className="whitespace-nowrap rounded-lg bg-blue-600 px-4 py-2 text-sm font-medium text-white hover:bg-blue-700 cursor-pointer"
                            >
                                + Add Contact
                            </button>
                        </div>
                    </div>

                    <div className="flex justify-end">
                        <input
                            type="search"
                            value={searchQuery}
                            onChange={(e) => setSearchQuery(e.target.value)}
                            placeholder="Search contacts on this page..."
                            className="w-full sm:w-72 rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-800 focus:outline-none focus:border-blue-500"
                        />
                    </div>
                </div>

                {error && (
                    <div className="mb-4 rounded bg-red-100 p-3 text-sm text-red-700">
                        {error}
                    </div>
                )}

                {loading ? (
                    <p>Loading contacts...</p>
                ) : (
                    <>
                        <ContactTable
                            contacts={filteredContacts}
                            onView={setProfileContact}
                            onEdit={handleEdit}
                            onDelete={setContactToDelete}
                        />

                        {pagination.totalElements > 0 && (
                            <div className="mt-4 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 rounded-xl border border-slate-200 bg-white px-4 py-3 text-sm text-slate-600">
                                <div>
                                    Showing <span className="font-medium text-slate-900">{rangeStart}</span>–
                                    <span className="font-medium text-slate-900">{rangeEnd}</span> of{" "}
                                    <span className="font-medium text-slate-900">{pagination.totalElements}</span>{" "}
                                    contact{pagination.totalElements === 1 ? "" : "s"}
                                </div>

                                <div className="flex flex-wrap items-center gap-3">
                                    <label className="flex items-center gap-2 text-xs text-slate-500">
                                        Rows per page
                                        <select
                                            aria-label="Rows per page"
                                            value={pageSize}
                                            onChange={handlePageSizeChange}
                                            disabled={loading}
                                            className="rounded border border-slate-300 bg-white px-2 py-1 text-sm text-slate-700"
                                        >
                                            {PAGE_SIZE_OPTIONS.map((size) => (
                                                <option key={size} value={size}>
                                                    {size}
                                                </option>
                                            ))}
                                        </select>
                                    </label>

                                    <div className="flex items-center gap-2">
                                        <button
                                            type="button"
                                            onClick={() => handlePageChange(page - 1)}
                                            disabled={!pagination.hasPrevious || loading}
                                            className="rounded border border-slate-300 px-3 py-1 text-slate-700 hover:bg-slate-50 disabled:opacity-50 disabled:cursor-not-allowed cursor-pointer"
                                        >
                                            Previous
                                        </button>
                                        <span className="text-xs font-medium text-slate-700">
                                            Page {page + 1} of {Math.max(pagination.totalPages, 1)}
                                        </span>
                                        <button
                                            type="button"
                                            onClick={() => handlePageChange(page + 1)}
                                            disabled={!pagination.hasNext || loading}
                                            className="rounded border border-slate-300 px-3 py-1 text-slate-700 hover:bg-slate-50 disabled:opacity-50 disabled:cursor-not-allowed cursor-pointer"
                                        >
                                            Next
                                        </button>
                                    </div>
                                </div>
                            </div>
                        )}
                    </>
                )}
            </main>

            <ContactProfileModal
                isOpen={Boolean(profileContact)}
                contact={profileContact}
                onClose={() => setProfileContact(null)}
                onEdit={(contact) => {
                    setProfileContact(null);
                    handleEdit(contact);
                }}
            />

            <ContactModal
                isOpen={isModalOpen}
                onClose={handleCloseModal}
                initialData={selectedContact}
                onSubmit={handleSave}
                saving={saving}
            />

            <DeleteConfirmDialog
                isOpen={Boolean(contactToDelete)}
                contact={contactToDelete}
                onConfirm={handleDelete}
                onCancel={() => setContactToDelete(null)}
                loading={deleting}
            />
        </div>
    );
}

export default Contacts;
