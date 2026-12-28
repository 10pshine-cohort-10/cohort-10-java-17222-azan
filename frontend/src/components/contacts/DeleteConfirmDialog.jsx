import { useId } from "react";
import ModalDialog from "./ModalDialog";

function DeleteConfirmDialog({
    isOpen,
    contact,
    onConfirm,
    onCancel,
    loading = false,
}) {
    const titleId = useId();

    return (
        <ModalDialog
            isOpen={isOpen}
            onClose={onCancel}
            labelledBy={titleId}
            preventClose={loading}
            panelClassName="w-full max-w-sm rounded-xl bg-white p-6 shadow-xl"
        >
            <h2 id={titleId} className="text-xl font-bold">Delete Contact?</h2>

            <p className="my-4 text-gray-600">
                Are you sure you want to delete{" "}
                <strong>{contact?.name}</strong>?
                This action cannot be undone.
            </p>

            <div className="flex justify-end gap-3">
                <button
                    type="button"
                    onClick={onCancel}
                    disabled={loading}
                    className="rounded border px-4 py-2"
                >
                    Cancel
                </button>

                <button
                    type="button"
                    onClick={onConfirm}
                    disabled={loading}
                    className="rounded bg-red-600 px-4 py-2 text-white disabled:opacity-50"
                >
                    {loading ? "Deleting..." : "Delete"}
                </button>
            </div>
        </ModalDialog>
    );
}

export default DeleteConfirmDialog;
