import {installReadOnlyRefresh} from './read-only-refresh.js';

const status = document.querySelector('[data-refresh-status]');
installReadOnlyRefresh({report(message) { if (status) status.textContent = message; }});
