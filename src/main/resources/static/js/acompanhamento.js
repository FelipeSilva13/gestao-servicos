// Atualizações em tempo real por consulta periódica (polling leve).
(function () {
  'use strict';

  // O script é incluído pelo cabeçalho e por algumas páginas: roda uma vez só
  if (window.__acompanhamentoAtivo) return;
  window.__acompanhamentoAtivo = true;

  var INTERVALO_NOTIFICACOES = 10000;
  var INTERVALO_ORDEM = 10000;
  var DURACAO_AVISO = 12000;
  var CHAVE_ULTIMA = 'notificacoes.ultimoId';

  function buscarJson(url) {
    return fetch(url, { credentials: 'same-origin', headers: { Accept: 'application/json' } })
      .then(function (r) { return r.ok ? r.json() : null; })
      .catch(function () { return null; });
  }

  function lerUltima() {
    try { var v = sessionStorage.getItem(CHAVE_ULTIMA); return v === null ? null : Number(v); } catch (e) { return null; }
  }

  function gravarUltima(id) {
    try { sessionStorage.setItem(CHAVE_ULTIMA, String(id)); } catch (e) { /* navegação privada */ }
  }

  // Aviso flutuante para cada notificação nova
  var areaAvisos = null;
  function mostrarAviso(n) {
    if (!areaAvisos) {
      areaAvisos = document.createElement('div');
      areaAvisos.className = 'toasts';
      areaAvisos.setAttribute('role', 'status');
      areaAvisos.setAttribute('aria-live', 'polite');
      document.body.appendChild(areaAvisos);
    }
    var aviso = document.createElement('a');
    aviso.className = 'toast';
    aviso.href = n.url;
    var texto = document.createElement('div');
    var titulo = document.createElement('strong');
    titulo.textContent = 'Nova notificação';
    texto.appendChild(titulo);
    texto.appendChild(document.createTextNode(n.mensagem));
    var fechar = document.createElement('button');
    fechar.type = 'button';
    fechar.className = 'toast-fechar';
    fechar.setAttribute('aria-label', 'Fechar aviso');
    fechar.textContent = '×';
    fechar.addEventListener('click', function (e) { e.preventDefault(); aviso.remove(); });
    aviso.appendChild(texto);
    aviso.appendChild(fechar);
    areaAvisos.appendChild(aviso);
    setTimeout(function () { aviso.remove(); }, DURACAO_AVISO);
  }

  // Contador do sino de notificações + avisos instantâneos
  var contadores = document.querySelectorAll('[data-notificacoes-contador]');
  if (contadores.length) {
    var ultima = lerUltima();

    var consultar = function () {
      var url = '/notificacoes/contagem' + (ultima === null ? '' : '?apos=' + ultima);
      buscarJson(url).then(function (dados) {
        if (!dados) return;
        contadores.forEach(function (el) {
          el.textContent = dados.naoLidas > 99 ? '99+' : String(dados.naoLidas);
          el.hidden = dados.naoLidas === 0;
        });
        // Mais antigas primeiro, para a mais recente ficar embaixo
        (dados.novas || []).slice().reverse().forEach(mostrarAviso);
        if (ultima === null || dados.ultimoId > ultima) {
          ultima = dados.ultimoId;
          gravarUltima(ultima);
        }
      });
    };

    consultar();
    setInterval(function () {
      if (!document.hidden) consultar();
    }, INTERVALO_NOTIFICACOES);
    document.addEventListener('visibilitychange', function () {
      if (!document.hidden) consultar();
    });
  }

  // Página de detalhe/acompanhamento: recarrega quando a ordem muda
  var ordem = document.querySelector('[data-acompanhar-url]');
  if (ordem) {
    var versaoAtual = ordem.getAttribute('data-versao');
    var aviso = document.querySelector('[data-aviso-atualizacao]');
    setInterval(function () {
      if (document.hidden) return;
      buscarJson(ordem.getAttribute('data-acompanhar-url')).then(function (dados) {
        if (!dados || dados.versao === versaoAtual) return;
        // Não interrompe quem está preenchendo um formulário
        var digitando = document.activeElement && /INPUT|TEXTAREA|SELECT/.test(document.activeElement.tagName);
        if (digitando && aviso) {
          aviso.hidden = false;
        } else {
          window.location.reload();
        }
      });
    }, INTERVALO_ORDEM);
  }
})();
