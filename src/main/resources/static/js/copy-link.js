// The "Copy" button next to a customer's link. Without JavaScript, or without https,
// the button stays hidden and the link can still be selected and copied by hand.
const button = document.getElementById('copy-link');
const link = document.getElementById('share-url');

if (button && navigator.clipboard) {
    button.hidden = false;
    button.addEventListener('click', async () => {
        try {
            await navigator.clipboard.writeText(link.value);
            button.textContent = 'Copied';
        } catch {
            link.select(); // the browser said no: select the link, ready to copy by hand
            button.textContent = 'Copy by hand';
        }
    });
}
