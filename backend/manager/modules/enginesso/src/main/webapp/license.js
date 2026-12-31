(function () {
    var button = document.getElementById('copyServerId');
    if (!button) {
        return;
    }
    button.addEventListener('click', function () {
        // execCommand is used because navigator.clipboard is not available on plain http pages
        var range = document.createRange();
        range.selectNodeContents(document.getElementById('serverId'));
        var selection = window.getSelection();
        selection.removeAllRanges();
        selection.addRange(range);
        if (document.execCommand('copy')) {
            button.textContent = button.getAttribute('data-copied');
        }
    });
})();
