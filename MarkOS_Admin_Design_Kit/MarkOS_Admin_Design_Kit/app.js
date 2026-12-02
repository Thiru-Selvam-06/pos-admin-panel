const pageNames = {
  dashboard: 'Dashboard', businesses: 'Businesses', subscriptions: 'Subscriptions',
  payments: 'Payments', activity: 'Activity'
};
const navButtons = [...document.querySelectorAll('.nav-item')];
const pages = [...document.querySelectorAll('.page')];
const breadcrumb = document.getElementById('breadcrumb-current');
function showPage(name) {
  pages.forEach(p => p.classList.toggle('active', p.id === `page-${name}`));
  navButtons.forEach(b => b.classList.toggle('active', b.dataset.page === name));
  breadcrumb.textContent = pageNames[name] || 'Dashboard';
  window.scrollTo({ top: 0, behavior: 'smooth' });
}
navButtons.forEach(button => button.addEventListener('click', () => showPage(button.dataset.page)));
document.querySelectorAll('[data-go]').forEach(button => button.addEventListener('click', () => showPage(button.dataset.go)));
const modal = document.getElementById('subscription-modal');
const toast = document.getElementById('preview-toast');
function openModal() { modal.classList.add('open'); modal.setAttribute('aria-hidden', 'false'); toast.classList.remove('show'); }
function closeModal() { modal.classList.remove('open'); modal.setAttribute('aria-hidden', 'true'); }
document.querySelectorAll('[data-open-modal]').forEach(button => button.addEventListener('click', openModal));
document.getElementById('close-modal').addEventListener('click', closeModal);
document.getElementById('cancel-modal').addEventListener('click', closeModal);
modal.addEventListener('click', event => { if (event.target === modal) closeModal(); });
document.getElementById('preview-save').addEventListener('click', () => toast.classList.add('show'));
document.querySelectorAll('.filter-tab').forEach(tab => tab.addEventListener('click', () => {
  tab.parentElement.querySelectorAll('.filter-tab').forEach(item => item.classList.remove('active'));
  tab.classList.add('active');
}));
document.addEventListener('keydown', event => { if (event.key === 'Escape') closeModal(); });
