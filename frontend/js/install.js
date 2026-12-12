let deferredPrompt;

window.addEventListener("beforeinstallprompt", (e) => {
    e.preventDefault();
    deferredPrompt = e;

    const installBtn = document.getElementById("installApp");
    if (installBtn) {
        installBtn.style.display = "block";
    }
});

document.addEventListener("DOMContentLoaded", () => {
    const installBtn = document.getElementById("installApp");

    if (!installBtn) return;

    installBtn.addEventListener("click", async () => {
        if (!deferredPrompt) return;

        deferredPrompt.prompt();

        const result = await deferredPrompt.userChoice;

        if (result.outcome === "accepted") {
            console.log("App installed");
        }

        deferredPrompt = null;
        installBtn.style.display = "none";
    });
});
