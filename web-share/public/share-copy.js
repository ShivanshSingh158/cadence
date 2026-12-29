(function () {
  var btns = document.querySelectorAll('[data-copy-url]');
  var status = document.querySelector('[data-status]');
  if (!btns || !btns.length) return;
  btns.forEach(function (btn) {
    btn.addEventListener('click', function () {
      var url = btn.getAttribute('data-copy-url') || window.location.href;
      if (!navigator.clipboard) return;
      navigator.clipboard.writeText(url).then(function () {
        var prev = btn.textContent;
        btn.textContent = 'Copied';
        if (status) status.textContent = 'Share link copied to clipboard.';
        setTimeout(function () { btn.textContent = prev; }, 1800);
      }).catch(function () {
        if (status) status.textContent = 'Could not copy share link.';
      });
    });
  });
})();
