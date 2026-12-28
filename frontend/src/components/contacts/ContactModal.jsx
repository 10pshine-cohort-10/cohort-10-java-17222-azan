import { useId } from "react";
import ContactForm from "./ContactForm";
import ModalDialog from "./ModalDialog";

function ContactModal({
    isOpen,
    onClose,
    initialData,
    onSubmit,
    saving = false,
}) {
    const titleId = useId();

    return (
        <ModalDialog
            isOpen={isOpen}
            onClose={onClose}
            labelledBy={titleId}
            preventClose={saving}
        >
            <h2 id={titleId} className="mb-5 text-xl font-bold">
                {initialData ? "Edit Contact" : "Add New Contact"}
            </h2>

            <ContactForm
                key={initialData?.id ?? "new"}
                initialData={initialData}
                onSubmit={onSubmit}
                onCancel={onClose}
                saving={saving}
            />
        </ModalDialog>
    );
}

export default ContactModal;
