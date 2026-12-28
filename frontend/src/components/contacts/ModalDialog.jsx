import { useEffect, useRef } from "react";

function ModalDialog({
    isOpen,
    onClose,
    labelledBy,
    preventClose = false,
    panelClassName = "w-full max-w-lg max-h-[calc(100vh-2rem)] overflow-y-auto rounded-xl bg-white p-6 shadow-xl",
    children,
}) {
    const dialogRef = useRef(null);
    const previousFocusRef = useRef(null);

    useEffect(() => {
        const dialog = dialogRef.current;
        if (isOpen && dialog) {
            if (!previousFocusRef.current) {
                previousFocusRef.current = document.activeElement;
            }
            if (!dialog.open) {
                dialog.showModal();
            }
        } else if (!isOpen && previousFocusRef.current) {
            if (previousFocusRef.current.isConnected && typeof previousFocusRef.current.focus === "function") {
                previousFocusRef.current.focus();
            }
            previousFocusRef.current = null;
        }
    }, [isOpen]);

    useEffect(() => {
        const dialog = dialogRef.current;
        return () => {
            if (dialog?.open) {
                dialog.close();
            }
            if (previousFocusRef.current?.isConnected && typeof previousFocusRef.current.focus === "function") {
                previousFocusRef.current.focus();
            }
        };
    }, []);

    if (!isOpen) return null;

    const handleCancel = (e) => {
        e.preventDefault();
        if (!preventClose) {
            onClose?.();
        }
    };

    const handleBackdropClick = (e) => {
        if (e.target === dialogRef.current && !preventClose) {
            onClose?.();
        }
    };

    return (
        <dialog
            ref={dialogRef}
            aria-labelledby={labelledBy}
            onCancel={handleCancel}
            onClick={handleBackdropClick}
            className="m-auto w-full max-w-fit bg-transparent p-4 backdrop:bg-black/50"
        >
            <div className={panelClassName} onClick={(e) => e.stopPropagation()}>
                {children}
            </div>
        </dialog>
    );
}

export default ModalDialog;
