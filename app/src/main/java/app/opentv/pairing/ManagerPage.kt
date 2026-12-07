/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.pairing

/**
 * The page a phone or laptop sees when managing the TV from the phone.
 *
 * Like [PairingPage], one self-contained document with nothing from the internet — no CDN, no
 * frameworks. The browser is talking to a television on the local network, which may have no route
 * to the internet at all. The fonts are the app's own, served by the TV ([ManagerServer] `/font`),
 * and the icons (Phosphor, MIT) are inlined below.
 *
 * It looks like MyTV's settings: the same teal, cards, pills and switches, sections in a glass bar
 * at the bottom (same order as the TV's settings, opening on Channels). All channel data arrives as
 * JSON and is rendered with `textContent`/DOM APIs (never string-built HTML), so a channel name full
 * of `<`, `"`, `|` or emoji can never break out into markup. Icons are the only innerHTML, and they
 * are constants.
 */
object ManagerPage {

    fun page(token: String): String = """
        <!DOCTYPE html>
        <html lang="en">
        <head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
        <meta name="robots" content="noindex, nofollow">
        <meta name="theme-color" content="#040E0B">
        <title>MyTV</title>
        <style>
          @font-face { font-family:Jakarta; font-weight:400; src:url('/font?n=jakarta_regular&t=$token') format('truetype'); }
          @font-face { font-family:Jakarta; font-weight:600; src:url('/font?n=jakarta_semibold&t=$token') format('truetype'); }
          @font-face { font-family:Jakarta; font-weight:700; src:url('/font?n=jakarta_bold&t=$token') format('truetype'); }
          @font-face { font-family:Oswald; font-weight:700; src:url('/font?n=oswald_bold&t=$token') format('truetype'); }
          :root { --p:#52DBC8; --bg:#040E0B; --sf:#0E1513; --card:#1D2422; --subs:#151B19; --on:#DEE4E1;
                  --onv:#9FA9A4; --dim:#5E6965; --foc:#1E443E; --edge:#333B39; --onp:#003730; --err:#FF8A80; --gold:#F5C451; }
          * { box-sizing:border-box; margin:0; padding:0; -webkit-tap-highlight-color:transparent; }
          html, body { background:var(--bg); }
          body { color:var(--on); font:15px/1.35 Jakarta,-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif;
                 max-width:620px; margin:0 auto; padding-bottom:calc(120px + env(safe-area-inset-bottom)); }
          svg.i { width:1em; height:1em; fill:currentColor; display:block; flex:none; }
          button, input, select, textarea { font:inherit; color:inherit; }
          [hidden] { display:none !important; }

          /* header */
          header { position:sticky; top:0; z-index:10; background:linear-gradient(var(--bg) 80%, rgba(4,14,11,0));
                   padding:calc(10px + env(safe-area-inset-top)) 16px 10px; display:flex; align-items:center; gap:10px; }
          .brand { display:flex; align-items:center; gap:8px; font:700 22px Oswald,sans-serif; letter-spacing:.5px; }
          .brand .i { color:var(--p); font-size:26px; }
          .tv { margin-left:auto; min-width:0; display:flex; align-items:center; gap:7px; background:var(--sf);
                border:1px solid var(--edge); border-radius:20px; padding:6px 12px; font-size:13px; color:var(--onv); }
          .tv span { white-space:nowrap; overflow:hidden; text-overflow:ellipsis; }
          .tv b { color:var(--on); font-weight:600; }
          .dot { width:8px; height:8px; border-radius:50%; background:var(--p); box-shadow:0 0 8px var(--p); flex:none; }

          /* page */
          main { padding:0 16px; }
          .kick { font-size:11px; letter-spacing:2.5px; color:var(--onv); font-weight:600; margin-top:8px; text-transform:uppercase; }
          .kick b { color:var(--p); font-weight:600; }
          h1 { font:700 38px/1.08 Oswald,sans-serif; text-transform:uppercase; letter-spacing:.5px; margin:2px 0 4px; overflow-wrap:anywhere; }
          h1.long { font-size:28px; }
          .desc { color:var(--onv); font-size:14px; margin-bottom:6px; }
          .grp { font-size:11px; letter-spacing:2.5px; color:var(--p); font-weight:700; margin:22px 4px 8px; text-transform:uppercase; }
          .hint { color:var(--onv); font-size:12.5px; padding:2px 4px 10px; }
          .empty { color:var(--onv); text-align:center; padding:30px 10px; font-size:14px; }

          /* rows and drop-downs, like the TV's settings rows */
          .row { background:var(--card); border-radius:13px; min-height:58px; padding:12px 14px; display:flex;
                 align-items:center; gap:13px; margin-bottom:8px; cursor:pointer; }
          .row:active { background:var(--foc); }
          .row > .i.ic { font-size:23px; color:var(--p); }
          .tx { flex:1; min-width:0; }
          .t { font-size:15.5px; font-weight:600; overflow-wrap:anywhere; }
          .d { font-size:12.5px; color:var(--onv); margin-top:2px; }
          .chev { color:var(--onv); font-size:16px; }
          details.acc { background:var(--card); border-radius:13px; margin-bottom:8px; overflow:hidden; }
          details.acc > summary { list-style:none; display:flex; align-items:center; gap:13px; padding:12px 14px; min-height:62px; cursor:pointer; }
          details.acc > summary::-webkit-details-marker { display:none; }
          details.acc > summary > .i.ic { font-size:23px; color:var(--p); }
          details.acc > summary .car { font-size:16px; color:var(--onv); transition:transform .2s; }
          details.acc[open] > summary { background:var(--foc); }
          details.acc[open] > summary .t { color:var(--p); }
          details.acc[open] > summary .car { transform:rotate(180deg); color:var(--p); }
          .in { background:var(--subs); padding:12px 12px 6px; }
          .in .row, .in .ch { background:var(--card); }

          /* pills and switches */
          .pills { display:flex; gap:8px; flex-wrap:wrap; margin-bottom:10px; }
          .pill { display:inline-flex; align-items:center; gap:6px; padding:8px 15px; border-radius:20px; font-size:13.5px; font-weight:600;
                  border:1.5px solid var(--edge); color:var(--onv); background:none; cursor:pointer; white-space:nowrap; }
          .pill .i { font-size:16px; }
          .pill:active { background:var(--foc); }
          .pill.on, .pill.go { background:var(--p); color:var(--onp); border-color:var(--p); font-weight:700; }
          .pill.danger { color:var(--err); border-color:#5a2f2c; }
          .pill.sm { padding:6px 12px; font-size:12.5px; }
          .sw { width:44px; height:25px; border-radius:13px; background:#3A4341; position:relative; flex:none; cursor:pointer; transition:background .15s; }
          .sw::after { content:""; position:absolute; left:3px; top:3px; width:19px; height:19px; border-radius:50%; background:#8D9893; transition:left .15s; }
          .sw.on { background:var(--p); }
          .sw.on::after { left:22px; background:var(--onp); }
          a.row { text-decoration:none; color:inherit; }
          .swrow { display:flex; align-items:center; gap:12px; background:var(--card); border-radius:13px; padding:12px 14px; margin-bottom:8px; cursor:pointer; }

          /* fields */
          .field { display:block; margin-bottom:10px; }
          .field > span { display:block; color:var(--onv); font-size:12px; font-weight:600; margin:0 0 5px 4px; }
          .field input, .field textarea, .search { width:100%; padding:11px 13px; font-size:16px; background:var(--bg);
                 border:1.5px solid var(--edge); border-radius:11px; outline:none; }
          .field input:focus, .field textarea:focus, .search:focus { border-color:var(--p); }
          .field textarea { font-family:ui-monospace,Menlo,monospace; font-size:13px; resize:vertical; }
          .searchbox { position:relative; margin:12px 0 0; }
          .searchbox .i { position:absolute; left:13px; top:50%; transform:translateY(-50%); color:var(--onv); font-size:18px; }
          .searchbox .search { padding-left:40px; }

          /* groups and channels */
          .ch { display:flex; align-items:center; gap:10px; background:var(--card); border-radius:12px; padding:8px 10px 8px 4px;
                margin-bottom:6px; cursor:pointer; min-height:56px; }
          .ch:active { background:var(--foc); }
          .ch.hid { opacity:.5; }
          .ch .count { color:var(--onv); font-size:13px; font-variant-numeric:tabular-nums; }
          .ch .fav { color:var(--gold); font-size:20px; margin-left:8px; }
          .handle { flex:none; width:30px; height:44px; display:flex; align-items:center; justify-content:center;
                    color:var(--dim); font-size:20px; cursor:grab; touch-action:none; user-select:none; -webkit-user-select:none; }
          .nohandle { width:8px; flex:none; }
          .dragging { background:var(--foc) !important; box-shadow:0 8px 22px rgba(0,0,0,.55), 0 0 0 1.5px var(--p) inset; position:relative; z-index:4; }
          .logo { width:42px; height:42px; border-radius:8px; background:#000; object-fit:contain; flex:none; }
          .logo.ini { display:flex; align-items:center; justify-content:center; font:700 15px Oswald,sans-serif; color:var(--onv); background:var(--subs); }
          .d.one { white-space:nowrap; overflow:hidden; text-overflow:ellipsis; font-weight:600; letter-spacing:.3px; }
          .hidtag { color:var(--err); margin-right:8px; }
          .q { display:inline-block; font-size:10.5px; font-weight:700; padding:1px 6px; margin:3px 4px 0 0; border-radius:6px;
               background:var(--subs); border:1px solid var(--edge); color:var(--onv); }
          .badge { display:inline-block; font-size:11px; font-weight:700; border-radius:8px; padding:2px 7px; color:var(--onp); background:var(--p); }
          .badge.off { background:var(--edge); color:var(--on); }
          .ibtn { width:38px; height:38px; flex:none; display:flex; align-items:center; justify-content:center; border-radius:10px;
                  font-size:20px; color:var(--onv); cursor:pointer; }
          .ibtn:active { background:var(--foc); }
          .ibtn.on { color:var(--gold); }
          .ibtn.seen { color:var(--p); }
          .rename { width:100%; padding:6px 9px; font-size:16px; font-weight:600; background:var(--bg); border:1.5px solid var(--p); border-radius:9px; outline:none; }
          .back { display:inline-flex; align-items:center; gap:6px; margin-top:8px; }
          .incl { display:flex; align-items:center; gap:10px; background:var(--card); border-radius:12px; padding:10px 12px; margin-bottom:6px; font-size:13.5px; }
          .dup { display:flex; align-items:center; gap:8px; background:var(--card); border-radius:12px; padding:10px 12px; margin-bottom:6px; }
          .dup .what { flex:1; min-width:0; font-size:13.5px; overflow-wrap:anywhere; }
          .dup .what b { color:var(--p); font-weight:600; }
          .subhead { font-size:13px; font-weight:700; color:var(--onv); margin:14px 4px 8px; }
          .privacy { color:var(--dim); font-size:12px; text-align:center; margin:26px 8px 0; line-height:1.5; }
          .bak { background:var(--card); border-radius:13px; padding:13px 14px; margin-bottom:8px; }

          /* rows described by the TV (Appearance, Playback) */
          .prow { background:var(--card); border-radius:13px; padding:12px 14px; margin-bottom:8px; }
          .prow .hd { display:flex; align-items:center; gap:12px; }
          .prow .pills { margin:10px 0 0; }
          .prow.click { cursor:pointer; }
          .prow.click:active { background:var(--foc); }
          .stepper { display:flex; align-items:center; gap:6px; flex:none; }
          .stepper .v { min-width:58px; text-align:center; font-weight:700; font-size:14.5px; }
          .sbtn { width:36px; height:36px; border-radius:50%; border:1.5px solid var(--edge); display:flex; align-items:center;
                  justify-content:center; font-size:18px; color:var(--on); cursor:pointer; }
          .sbtn:active { background:var(--foc); }
          .sbtn.off { opacity:.3; pointer-events:none; }
          .val { color:var(--onv); font-size:14px; display:flex; align-items:center; gap:4px; flex:none; max-width:45%; text-align:right; }
          .prow .textrow { display:flex; gap:8px; margin-top:10px; }
          .prow .textrow input { flex:1; min-width:0; padding:10px 12px; font-size:15px; background:var(--bg); border:1.5px solid var(--edge); border-radius:11px; outline:none; }
          /* providers */
          .prov { background:var(--card); border-radius:13px; padding:13px 14px; margin-bottom:8px; }
          .prov.off { opacity:.6; }
          .prov .hd { display:flex; align-items:center; gap:12px; margin-bottom:10px; }
          .prov .hd > .i { font-size:23px; color:var(--p); }
          .prov .fmt { margin:2px 0 0; }
          .sublabel { font-size:12px; color:var(--onv); font-weight:600; margin:10px 2px 6px; }
          .feed .d { overflow-wrap:anywhere; }

          /* bottom bar: a glass pill clear of the edges, sliding teal token on the open section */
          .fade { position:fixed; left:0; right:0; bottom:0; height:calc(128px + env(safe-area-inset-bottom)); z-index:15; pointer-events:none;
                  background:linear-gradient(rgba(4,14,11,0), rgba(4,14,11,.3) 50%, rgba(4,14,11,.7));
                  -webkit-backdrop-filter:blur(3px); backdrop-filter:blur(3px);
                  -webkit-mask:linear-gradient(transparent, #000 55%); mask:linear-gradient(transparent, #000 55%); }
          nav.bar { position:fixed; left:50%; transform:translateX(-50%); bottom:max(12px, env(safe-area-inset-bottom)); z-index:20;
                    width:min(420px, calc(100% - 24px)); border-radius:999px; padding:6px; overflow:hidden;
                    background:rgba(14,21,19,.55); border:1px solid rgba(255,255,255,.10); border-top-color:rgba(255,255,255,.2);
                    box-shadow:0 10px 30px rgba(0,0,0,.55); -webkit-backdrop-filter:blur(18px) saturate(160%); backdrop-filter:blur(18px) saturate(160%); }
          .scr { position:relative; display:flex; overflow-x:auto; scrollbar-width:none; scroll-behavior:smooth; }
          .scr::-webkit-scrollbar { display:none; }
          .scr.many { -webkit-mask:linear-gradient(90deg, transparent, #000 14px, #000 calc(100% - 14px), transparent);
                      mask:linear-gradient(90deg, transparent, #000 14px, #000 calc(100% - 14px), transparent); }
          .tab { position:relative; z-index:1; flex:1 0 74px; display:flex; flex-direction:column; align-items:center; gap:3px;
                 padding:8px 0 7px; border-radius:24px; color:var(--onv); font-size:10.5px; font-weight:700; cursor:pointer; white-space:nowrap; }
          .tab .i { font-size:24px; }
          .tab .f { display:none; }
          .tab.on { color:var(--p); }
          .tab.on .o { display:none; }
          .tab.on .f { display:block; }
          .blob { position:absolute; z-index:0; top:0; bottom:0; border-radius:24px; background:rgba(82,219,200,.14);
                  box-shadow:inset 0 0 0 1px rgba(82,219,200,.55); transition:left .3s cubic-bezier(.3,.8,.3,1), width .3s; }

          /* toast */
          #status { position:fixed; left:50%; bottom:calc(96px + env(safe-area-inset-bottom)); transform:translate(-50%, 12px); opacity:0;
                    max-width:calc(100% - 32px); padding:10px 16px; border-radius:20px; font-size:13.5px; font-weight:600; z-index:25;
                    background:var(--foc); color:var(--p); transition:opacity .25s, transform .25s; pointer-events:none;
                    display:flex; align-items:center; gap:8px; box-shadow:0 8px 24px rgba(0,0,0,.45); }
          #status .i { font-size:18px; }
          #status.show { opacity:1; transform:translate(-50%, 0); }
          #status.err { background:#3a1f1d; color:#ffc9c2; }

          /* bottom sheet (pick a target) and the yes/no window */
          .sheet { position:fixed; inset:0; z-index:30; background:rgba(0,0,0,.6); display:flex; align-items:flex-end; justify-content:center; }
          .sheetbox { width:100%; max-width:620px; max-height:85vh; overflow:auto; background:var(--sf); border-radius:22px 22px 0 0;
                      padding:16px 16px calc(16px + env(safe-area-inset-bottom)); border:1px solid var(--edge); border-bottom:0; }
          .sheethead { display:flex; justify-content:space-between; align-items:center; gap:10px; margin-bottom:12px; }
          .sheethead .t { font:700 20px Oswald,sans-serif; text-transform:uppercase; }
          .sheet .searchbox { margin:0 0 10px; }
          .ask { position:fixed; inset:0; z-index:40; background:rgba(0,0,0,.65); display:flex; align-items:center; justify-content:center; padding:24px; }
          .askbox { width:100%; max-width:400px; background:var(--sf); border:1px solid var(--edge); border-radius:22px; padding:22px 20px 18px; }
          .askbox .t { font:700 22px Oswald,sans-serif; text-transform:uppercase; margin-bottom:8px; }
          .askbox .d { font-size:14px; margin-bottom:18px; }
          .askbox .pills { justify-content:flex-end; margin:0; }

          /* the TV closed the window */
          #closed { position:fixed; inset:0; z-index:50; background:var(--bg); display:flex; flex-direction:column; align-items:center;
                    justify-content:center; text-align:center; padding:30px; gap:12px; }
          #closed .i { font-size:54px; color:var(--p); }
          #closed .t { font:700 30px Oswald,sans-serif; text-transform:uppercase; }
          #closed .d { font-size:15px; max-width:320px; }
        </style>
        </head>
        <body>
          <header>
            <div class="brand"><i data-i="f_television-simple"></i>MyTV</div>
            <div class="tv" id="tvPill" hidden><i class="dot"></i><span><span>Connected to</span> <b id="tvName"></b></span></div>
          </header>

          <main>
          <!-- ===== SOURCES ===== -->
          <section class="sect" id="s-sources" hidden>
            <div class="kick"><span>Settings</span> · <b>Sources</b></div>
            <h1>Sources</h1>
            <p class="desc">Providers and VPN. With a real keyboard instead of the remote.</p>

            <div class="grp">Providers</div>
            <div id="provList"><div class="empty">Loading…</div></div>
            <details class="acc" id="provCard">
              <summary><i class="ic" data-i="r_plus-circle"></i><div class="tx"><div class="t" id="provCardTitle">Add a provider</div><div class="d">Xtream, M3U or Stalker portal</div></div><i class="car" data-i="r_caret-down"></i></summary>
              <div class="in">
                <div class="pills" id="provKind">
                  <button class="pill on" data-v="xtream">Xtream</button>
                  <button class="pill" data-v="m3u">M3U</button>
                  <button class="pill" data-v="stalker">Stalker</button>
                </div>
                <label class="field"><span>Name (optional)</span>
                  <input id="provName" placeholder="My provider" autocapitalize="off" autocorrect="off" spellcheck="false"></label>
                <label class="field"><span id="provUrlLabel">Server address</span>
                  <input id="provUrl" placeholder="http://example.com:8080" autocapitalize="off" autocorrect="off" spellcheck="false"></label>
                <label class="field" id="provUserField"><span>Username</span>
                  <input id="provUser" autocapitalize="off" autocorrect="off" spellcheck="false"></label>
                <label class="field" id="provPassField"><span>Password</span>
                  <input id="provPass" type="password" autocomplete="off"></label>
                <label class="field" id="provMacField"><span>MAC address</span>
                  <input id="provMac" placeholder="00:1A:79:xx:xx:xx" autocapitalize="off" autocorrect="off" spellcheck="false"></label>
                <p class="hint">Your login stays on the TV.</p>
                <div class="pills">
                  <button class="pill" id="provTest"><i data-i="r_plugs-connected"></i><span>Test</span></button>
                  <button class="pill go" id="provSave"><span id="provSaveLabel">Add &amp; load channels</span></button>
                  <button class="pill" id="provCancel" hidden><span>Cancel</span></button>
                </div>
              </div>
            </details>

            <div class="grp">What to download</div>
            <div class="prow">
              <div class="hd"><div class="tx"><div class="t">Content</div><div class="d">Switch off what you don't use and syncing gets faster. You can switch it back on any time.</div></div></div>
              <div class="pills" id="contentPills">
                <button class="pill" data-i2="0">Live TV</button><button class="pill" data-i2="1">Films</button><button class="pill" data-i2="2">Series</button>
              </div>
            </div>
            <div class="row" id="refreshAll"><i class="ic" data-i="r_arrows-clockwise"></i><div class="tx"><div class="t">Refresh the catalogue now</div>
              <div class="d">Download channels, films and series again from every provider</div></div></div>

            <div class="grp">Guide</div>
            <details class="acc" id="guideCard">
              <summary><i class="ic" data-i="r_television-simple"></i><div class="tx"><div class="t">TV guide</div><div class="d" id="guideSum">Guide sources and free XMLTV feeds</div></div><i class="car" data-i="r_caret-down"></i></summary>
              <div class="in">
                <div id="feedList"></div>
                <div class="sublabel">Add your own guide (XMLTV URL)</div>
                <label class="field"><input id="feedName" placeholder="Name (optional)" autocapitalize="off" autocorrect="off" spellcheck="false"></label>
                <label class="field"><input id="feedUrl" type="url" placeholder="https://…/guide.xml.gz" autocapitalize="off" autocorrect="off" spellcheck="false"></label>
                <div class="pills">
                  <button class="pill go" id="feedAdd"><i data-i="r_plus"></i><span>Add guide</span></button>
                  <button class="pill" id="feedRefresh"><i data-i="r_arrows-clockwise"></i><span>Download now</span></button>
                </div>
              </div>
            </details>

            <div class="grp">Films and series</div>
            <details class="acc" id="addonCard">
              <summary><i class="ic" data-i="r_puzzle-piece"></i><div class="tx"><div class="t">Add-ons</div><div class="d" id="addonSum"></div></div><i class="car" data-i="r_caret-down"></i></summary>
              <div class="in">
                <p class="hint">Stremio add-ons for films and series. Paste the manifest address (…/manifest.json): the TV checks it before saving. A debrid key stays inside the add-on's own address, on the TV.</p>
                <div id="addonList"></div>
                <label class="field"><span>Add-on address</span>
                  <input id="addonUrl" type="url" placeholder="https://…/manifest.json" autocapitalize="off" autocorrect="off" spellcheck="false"></label>
                <div class="pills"><button class="pill go" id="addonAdd"><span>Add add-on</span></button></div>
              </div>
            </details>
            <details class="acc" id="tmdbCard">
              <summary><i class="ic" data-i="r_film-slate"></i><div class="tx"><div class="t">TMDB</div><div class="d" id="tmdbSum"></div></div><i class="car" data-i="r_caret-down"></i></summary>
              <div class="in">
                <p class="hint">Your own free TMDB key fills in posters, plots and cast the provider left blank. It stays on the TV and is never shown again.</p>
                <label class="field"><span>TMDB API key</span>
                  <input id="tmdbKey" autocapitalize="off" autocorrect="off" spellcheck="false" autocomplete="off"></label>
                <div class="pills"><button class="pill go" id="tmdbSave"><span>Save</span></button><button class="pill" id="tmdbClear" hidden><span>Remove key</span></button></div>
              </div>
            </details>

            <div class="grp">Network</div>
            <details class="acc" id="vpnCard">
              <summary><i class="ic" data-i="r_shield-check"></i><div class="tx"><div class="t">VPN</div><div class="d" id="vpnSum"></div></div><i class="car" data-i="r_caret-down"></i></summary>
              <div class="in">
                <div class="swrow" id="vpnOnRow"><div class="tx"><div class="t">Use the VPN</div>
                  <div class="d">A WireGuard tunnel inside the app only: nothing else on the TV goes through it.</div></div><i class="sw" id="vpnOn"></i></div>
                <div id="vpnBox">
                  <label class="field"><span>NordVPN token or WireGuard configuration</span>
                    <textarea id="vpnSecret" rows="4" autocapitalize="off" autocorrect="off" spellcheck="false" placeholder="NordVPN access token, or the whole [Interface]/[Peer] file"></textarea></label>
                  <p class="hint" id="vpnInfo"></p>
                  <div class="pills"><button class="pill go" id="vpnSave"><span>Save</span></button></div>
                </div>
              </div>
            </details>
          </section>

          <!-- ===== CHANNELS ===== -->
          <section class="sect" id="s-channels">
            <div id="catView">
              <div class="kick"><span>Settings</span> · <b>Channels</b></div>
              <h1>Channels</h1>
              <p class="desc">Changes reach the TV the moment you make them.</p>
              <div class="searchbox"><i data-i="r_magnifying-glass"></i>
                <input id="catSearch" class="search" type="text" placeholder="Filter groups…" autocapitalize="off" autocorrect="off" spellcheck="false"></div>

              <div class="grp">Groups</div>
              <p class="hint" id="catHint">In the TV's order. Hold the dots and drag to move a group; tap one to open it.</p>
              <div id="catList"><div class="empty">Loading…</div></div>
              <div id="catEmpty" class="empty" hidden></div>
              <details class="acc" id="offCard" hidden>
                <summary><i class="ic" data-i="r_power"></i><div class="tx"><div class="t" id="offHead">Switched-off groups</div><div class="d">Their channels are not on the TV</div></div><i class="car" data-i="r_caret-down"></i></summary>
                <div class="in">
                  <div class="searchbox" style="margin:0 0 10px"><i data-i="r_magnifying-glass"></i>
                    <input id="offSearch" class="search" type="text" placeholder="Filter…" autocapitalize="off" autocorrect="off" spellcheck="false"></div>
                  <div id="offList"></div>
                </div>
              </details>

              <div class="grp">Categories</div>
              <details class="acc" id="catsCard">
                <summary><i class="ic" data-i="r_squares-four"></i><div class="tx"><div class="t">Categories</div><div class="d" id="catsSum">Switch off whole categories you never watch</div></div><i class="car" data-i="r_caret-down"></i></summary>
                <div class="in">
                  <div class="pills" id="catsKind">
                    <button class="pill on" data-v="LIVE">Live</button><button class="pill" data-v="MOVIE">Films</button><button class="pill" data-v="SERIES">Series</button>
                  </div>
                  <div id="catsRules">
                    <div class="swrow" id="itOnlyRow"><div class="tx"><div class="t">Italian only</div><div class="d">Switches off live categories in other languages, even ones the provider adds later.</div></div><i class="sw" id="itOnly"></i></div>
                    <div class="swrow" id="fSportRow"><div class="tx"><div class="t">International sport</div><div class="d">ESPN+, NBA/NHL/MLB Pass, NCAA, PPV, beIN… with foreign commentary.</div></div><i class="sw" id="fSport"></i></div>
                  </div>
                  <div class="searchbox" style="margin:0 0 10px"><i data-i="r_magnifying-glass"></i>
                    <input id="catsSearch" class="search" type="text" placeholder="Filter…" autocapitalize="off" autocorrect="off" spellcheck="false"></div>
                  <div id="catsList"></div>
                </div>
              </details>

              <div class="grp">Merges</div>
              <details class="acc" id="dupCard">
                <summary><i class="ic" data-i="r_copy"></i><div class="tx"><div class="t">Duplicate channels</div><div class="d">Merge or ignore, one pair at a time</div></div><i class="car" data-i="r_caret-down"></i></summary>
                <div class="in">
                  <p class="hint">Channels that look like the same one under two names. Merged, they are one row on the TV, even after refreshes.</p>
                  <div id="dupList"></div>
                  <div class="subhead" id="mergedHead" hidden>Merged channels</div>
                  <div id="mergedList"></div>
                </div>
              </details>

              <div class="grp">Logos</div>
              <details class="acc" id="logoCard">
                <summary><i class="ic" data-i="r_image"></i><div class="tx"><div class="t">Logos</div><div class="d">Where channel and group logos come from</div></div><i class="car" data-i="r_caret-down"></i></summary>
                <div class="in">
                  <div class="field"><span>Channel logos</span></div>
                  <div class="pills" id="logoSource">
                    <button class="pill" data-v="PROVIDER">Provider only</button>
                    <button class="pill" data-v="PROVIDER_THEN_EXTERNAL">Provider, then outside</button>
                    <button class="pill" data-v="EXTERNAL_THEN_PROVIDER">Outside, then provider</button>
                  </div>
                  <p class="hint">Outside logos are your logo pack, then the free TV guides' ones. A logo picked by hand always wins.</p>
                  <div class="swrow" id="logoGroupsRow"><div class="tx"><div class="t">Group logos from outside</div>
                    <div class="d">Broadcaster logos and flags beside the groups</div></div><i class="sw" id="logoGroups"></i></div>
                  <div id="logoPackBox">
                    <label class="field"><span>Logo pack address</span>
                      <input id="logoUrl" type="url" placeholder="https://…/index.json" autocapitalize="off" autocorrect="off" spellcheck="false"></label>
                    <p class="hint" id="logoInfo"></p>
                    <div class="pills"><button class="pill go" id="logoSave"><span>Save &amp; load</span></button></div>
                  </div>
                </div>
              </details>
            </div>

            <div id="chanView" hidden>
              <button class="pill back" id="back"><i data-i="r_caret-left"></i><span>Groups</span></button>
              <div class="kick" style="margin-top:12px"><span>Channels</span> · <b>Group</b></div>
              <h1 id="chanHead"></h1>
              <div id="groupTools"></div>
              <p class="hint" id="chanHint">Tap a name to rename it. Star = favourite, eye = show/hide, dots = merge, hold and drag to move.</p>
              <div id="chanList"></div>
              <div id="chanEmpty" class="empty" hidden></div>
            </div>
          </section>

          <!-- ===== APPEARANCE ===== -->
          <section class="sect" id="s-appearance" hidden>
            <div class="kick"><span>Settings</span> · <b>Appearance</b></div>
            <h1>Appearance</h1>
            <p class="desc">How MyTV looks on the TV.</p>
            <div id="prefs-appearance"><div class="empty">Loading…</div></div>
          </section>

          <!-- ===== PLAYBACK ===== -->
          <section class="sect" id="s-playback" hidden>
            <div class="kick"><span>Settings</span> · <b>Playback</b></div>
            <h1>Playback</h1>
            <p class="desc">Quality, feeds and what to do when a channel stalls.</p>
            <div id="prefs-playback"><div class="empty">Loading…</div></div>
          </section>

          <!-- ===== RECORDINGS ===== -->
          <section class="sect" id="s-recordings" hidden>
            <div class="kick"><span>Settings</span> · <b>Recordings</b></div>
            <h1>Recordings</h1>
            <p class="desc">Save recordings on a network drive.</p>
            <div class="grp">Network drive</div>
            <details class="acc" id="recCard" open>
              <summary><i class="ic" data-i="r_folder"></i><div class="tx"><div class="t">NAS (SMB)</div><div class="d" id="recSum"></div></div><i class="car" data-i="r_caret-down"></i></summary>
              <div class="in">
                <label class="field"><span>Server (IP address)</span>
                  <input id="recHost" placeholder="192.168.0.214" autocapitalize="off" autocorrect="off" spellcheck="false"></label>
                <label class="field"><span>Share</span>
                  <input id="recShare" placeholder="OpenTV" autocapitalize="off" autocorrect="off" spellcheck="false"></label>
                <label class="field"><span>Folder (optional)</span>
                  <input id="recFolder" placeholder="(leave blank)" autocapitalize="off" autocorrect="off" spellcheck="false"></label>
                <label class="field"><span>Username</span>
                  <input id="recUser" placeholder="record" autocapitalize="off" autocorrect="off" spellcheck="false"></label>
                <label class="field"><span>Password</span>
                  <input id="recPass" type="password" autocomplete="off"></label>
                <p class="hint">The password stays on the TV.</p>
                <div class="pills">
                  <button class="pill" id="recTest"><i data-i="r_plugs-connected"></i><span>Test connection</span></button>
                  <button class="pill go" id="recSave"><span>Save &amp; use NAS</span></button>
                </div>
              </div>
            </details>
          </section>

          <!-- ===== PARENTAL ===== -->
          <section class="sect" id="s-parental" hidden>
            <div class="kick"><span>Settings</span> · <b>Parental</b></div>
            <h1>Parental</h1>
            <p class="desc">Groups to keep out of the guide, behind a PIN.</p>
            <div id="parLock" hidden>
              <p class="hint" id="parLockText">Enter the TV's parental PIN.</p>
              <label class="field"><span>PIN</span>
                <input id="parPin" type="password" inputmode="numeric" maxlength="4" autocomplete="off"></label>
              <div class="pills"><button class="pill go" id="parOpen"><span>Unlock</span></button></div>
            </div>
            <div id="parBody" hidden>
              <div class="grp">PIN</div>
              <div class="row" id="parPinRow"><i class="ic" data-i="r_key"></i><div class="tx"><div class="t">PIN</div><div class="d" id="parPinSum"></div></div><i class="chev" data-i="r_caret-right"></i></div>
              <div class="row" id="parPinClear" hidden><i class="ic" data-i="r_trash"></i><div class="tx"><div class="t">Remove PIN</div><div class="d">Anyone can open Parental on the TV again</div></div></div>
              <div class="grp">Hidden groups</div>
              <p class="hint">Hidden groups vanish from Live TV — list, All channels and search — until shown again.</p>
              <div class="swrow" id="parShowRow"><div class="tx"><div class="t">Show hidden groups</div><div class="d">Until MyTV restarts on the TV</div></div><i class="sw" id="parShow"></i></div>
              <div class="searchbox" style="margin:10px 0"><i data-i="r_magnifying-glass"></i>
                <input id="parSearch" class="search" type="text" placeholder="Filter…" autocapitalize="off" autocorrect="off" spellcheck="false"></div>
              <div id="parList"></div>
            </div>
          </section>

          <!-- ===== SYSTEM ===== -->
          <section class="sect" id="s-system" hidden>
            <div class="kick"><span>Settings</span> · <b>System</b></div>
            <h1>System</h1>
            <p class="desc">Sync, version, backup and restore.</p>
            <div class="grp">Sync</div>
            <details class="acc" id="syncCard">
              <summary><i class="ic" data-i="r_arrows-clockwise"></i><div class="tx"><div class="t">Sync through the NAS</div><div class="d" id="syncSum"></div></div><i class="car" data-i="r_caret-down"></i></summary>
              <div class="in">
                <p class="hint">Every MyTV drops its “continue watching” into a folder on your NAS and reads the others'. No server, no account.</p>
                <div id="syncNeeds" class="hint" hidden>Set up the NAS under Recordings first.</div>
                <div id="syncBox">
                  <div class="swrow" id="syncAutoRow"><div class="tx"><div class="t">Sync automatically</div><div class="d">When MyTV starts and every few hours</div></div><i class="sw" id="syncAuto"></i></div>
                  <div class="pills"><button class="pill go" id="syncNow"><i data-i="r_arrows-clockwise"></i><span>Sync now</span></button></div>
                  <p class="hint" id="syncMsg"></p>
                </div>
                <p class="hint">Sharing straight from one TV to another stays on the TV (Settings › System › Sync).</p>
              </div>
            </details>

            <div class="grp">About</div>
            <div class="row" id="aboutRow"><i class="ic" data-i="r_info"></i><div class="tx"><div class="t" id="aboutVer">MyTV</div><div class="d" id="aboutSum">Check for updates</div></div></div>
            <a class="row" href="https://github.com/sonnysini/MyTV/releases" target="_blank" rel="noopener"><i class="ic" data-i="r_download-simple"></i><div class="tx"><div class="t">Release notes</div><div class="d">github.com/sonnysini/MyTV</div></div><i class="chev" data-i="r_caret-right"></i></a>

            <div class="grp">Backup</div>
            <div class="row" id="bakDownload"><i class="ic" data-i="r_download-simple"></i><div class="tx"><div class="t">Download settings</div>
              <div class="d">Settings, guide feeds, merges and order. Never your provider login, NAS password or TMDB key.</div></div></div>
            <label class="row" for="bakFile"><i class="ic" data-i="r_upload-simple"></i><div class="tx"><div class="t">Restore from a file</div>
              <div class="d">A file downloaded from MyTV</div></div></label>
            <input id="bakFile" type="file" accept=".json,application/json" style="position:absolute;width:1px;height:1px;opacity:0;pointer-events:none">
            <div class="bak" id="bakChoice" hidden>
              <p class="hint" id="bakInfo" style="padding-left:0"></p>
              <div class="swrow" id="bakMergesRow" style="background:var(--subs)"><div class="tx"><div class="t" id="bakMergesLabel">Channel merges</div></div><i class="sw on" id="bakMerges"></i></div>
              <div class="swrow" id="bakSettingsRow" style="background:var(--subs)"><div class="tx"><div class="t">Settings</div><div class="d">Playback, quality, look, categories, guide feeds…</div></div><i class="sw on" id="bakSettings"></i></div>
              <div class="pills" style="margin:4px 0 0"><button class="pill go" id="bakRestore"><span>Import</span></button></div>
            </div>
            <p class="privacy">This page is served by your television, over your own network — there is no MyTV account and no MyTV server. Nothing you change here leaves your home.</p>
          </section>
          </main>

          <div class="fade"></div>
          <nav class="bar"><div class="scr" id="scr"><span class="blob" id="blob"></span>
            <a class="tab" data-s="sources"><i class="o" data-i="r_hard-drives"></i><i class="f" data-i="f_hard-drives"></i><span>Sources</span></a>
            <a class="tab on" data-s="channels"><i class="o" data-i="r_list-bullets"></i><i class="f" data-i="f_list-bullets"></i><span>Channels</span></a>
            <a class="tab" data-s="appearance"><i class="o" data-i="r_palette"></i><i class="f" data-i="f_palette"></i><span>Appearance</span></a>
            <a class="tab" data-s="playback"><i class="o" data-i="r_play-circle"></i><i class="f" data-i="f_play-circle"></i><span>Playback</span></a>
            <a class="tab" data-s="recordings"><i class="o" data-i="r_record"></i><i class="f" data-i="f_record"></i><span>Recordings</span></a>
            <a class="tab" data-s="parental"><i class="o" data-i="r_lock-simple"></i><i class="f" data-i="f_lock-simple"></i><span>Parental</span></a>
            <a class="tab" data-s="system"><i class="o" data-i="r_gear-six"></i><i class="f" data-i="f_gear-six"></i><span>System</span></a>
          </div></nav>

          <div id="status"></div>

          <div id="sheet" class="sheet" hidden>
            <div class="sheetbox">
              <div class="sheethead"><span class="t" id="sheetTitle"></span><span class="ibtn" id="sheetClose"><i data-i="r_x"></i></span></div>
              <div class="searchbox" id="sheetSearchBox"><i data-i="r_magnifying-glass"></i>
                <input id="sheetSearch" class="search" type="text" placeholder="Search every channel…" autocapitalize="off" autocorrect="off" spellcheck="false"></div>
              <div id="sheetList"></div>
            </div>
          </div>

          <div id="ask" class="ask" hidden>
            <div class="askbox"><div class="t" id="askTitle"></div><div class="d" id="askText"></div>
              <label class="field" id="askField" hidden><input id="askInput" autocapitalize="off" autocorrect="off" spellcheck="false"></label>
              <div class="pills"><button class="pill" id="askNo"><span>Cancel</span></button><button class="pill go" id="askYes"></button></div></div>
          </div>

          <div id="closed" hidden>
            <i data-i="r_wifi-slash"></i>
            <div class="t">Connection closed</div>
            <div class="d">The TV is no longer sharing its settings. Open “Manage from your phone” on the TV again and scan the new QR code.</div>
          </div>

        <script>
          var EMBEDDED_TOKEN = "$token";
          var token = new URLSearchParams(location.search).get('t') || EMBEDDED_TOKEN;

          // Phosphor icons (MIT), 256×256, drawn in currentColor. r_ = regular, f_ = fill.
          var IC = {"f_check-circle":'<path d="M128,24A104,104,0,1,0,232,128,104.11,104.11,0,0,0,128,24Zm45.66,85.66-56,56a8,8,0,0,1-11.32,0l-24-24a8,8,0,0,1,11.32-11.32L112,148.69l50.34-50.35a8,8,0,0,1,11.32,11.32Z"/>',"f_gear-six":'<path d="M237.94,107.21a8,8,0,0,0-3.89-5.4l-29.83-17-.12-33.62a8,8,0,0,0-2.83-6.08,111.91,111.91,0,0,0-36.72-20.67,8,8,0,0,0-6.46.59L128,41.85,97.88,25a8,8,0,0,0-6.47-.6A111.92,111.92,0,0,0,54.73,45.15a8,8,0,0,0-2.83,6.07l-.15,33.65-29.83,17a8,8,0,0,0-3.89,5.4,106.47,106.47,0,0,0,0,41.56,8,8,0,0,0,3.89,5.4l29.83,17,.12,33.63a8,8,0,0,0,2.83,6.08,111.91,111.91,0,0,0,36.72,20.67,8,8,0,0,0,6.46-.59L128,214.15,158.12,231a7.91,7.91,0,0,0,3.9,1,8.09,8.09,0,0,0,2.57-.42,112.1,112.1,0,0,0,36.68-20.73,8,8,0,0,0,2.83-6.07l.15-33.65,29.83-17a8,8,0,0,0,3.89-5.4A106.47,106.47,0,0,0,237.94,107.21ZM128,168a40,40,0,1,1,40-40A40,40,0,0,1,128,168Z"/>',"f_hard-drives":'<path d="M208,40H48A16,16,0,0,0,32,56v48a16,16,0,0,0,16,16H208a16,16,0,0,0,16-16V56A16,16,0,0,0,208,40ZM180,92a12,12,0,1,1,12-12A12,12,0,0,1,180,92Z"/><path d="M208,136H48a16,16,0,0,0-16,16v48a16,16,0,0,0,16,16H208a16,16,0,0,0,16-16V152A16,16,0,0,0,208,136Zm-28,52a12,12,0,1,1,12-12A12,12,0,0,1,180,188Z"/>',"f_list-bullets":'<path d="M208,32H48A16,16,0,0,0,32,48V208a16,16,0,0,0,16,16H208a16,16,0,0,0,16-16V48A16,16,0,0,0,208,32ZM68,188a12,12,0,1,1,12-12A12,12,0,0,1,68,188Zm0-48a12,12,0,1,1,12-12A12,12,0,0,1,68,140Zm0-48A12,12,0,1,1,80,80,12,12,0,0,1,68,92Zm124,92H104a8,8,0,0,1,0-16h88a8,8,0,0,1,0,16Zm0-48H104a8,8,0,0,1,0-16h88a8,8,0,0,1,0,16Zm0-48H104a8,8,0,0,1,0-16h88a8,8,0,0,1,0,16Z"/>',"f_palette":'<path d="M200.77,53.89A103.27,103.27,0,0,0,128,24h-1.07A104,104,0,0,0,24,128c0,43,26.58,79.06,69.36,94.17A32,32,0,0,0,136,192a16,16,0,0,1,16-16h46.21a31.81,31.81,0,0,0,31.2-24.88,104.43,104.43,0,0,0,2.59-24A103.28,103.28,0,0,0,200.77,53.89ZM84,168a12,12,0,1,1,12-12A12,12,0,0,1,84,168Zm0-56a12,12,0,1,1,12-12A12,12,0,0,1,84,112Zm44-24a12,12,0,1,1,12-12A12,12,0,0,1,128,88Zm44,24a12,12,0,1,1,12-12A12,12,0,0,1,172,112Z"/>',"f_play-circle":'<path d="M128,24A104,104,0,1,0,232,128,104.11,104.11,0,0,0,128,24Zm40.55,110.58-52,36A8,8,0,0,1,104,164V92a8,8,0,0,1,12.55-6.58l52,36a8,8,0,0,1,0,13.16Z"/>',"f_record":'<path d="M128,24A104,104,0,1,0,232,128,104.11,104.11,0,0,0,128,24Zm0,192a88,88,0,1,1,88-88A88.1,88.1,0,0,1,128,216Zm72-88a72,72,0,1,1-72-72A72.08,72.08,0,0,1,200,128Z"/>',"f_star":'<path d="M234.29,114.85l-45,38.83L203,211.75a16.4,16.4,0,0,1-24.5,17.82L128,198.49,77.47,229.57A16.4,16.4,0,0,1,53,211.75l13.76-58.07-45-38.83A16.46,16.46,0,0,1,31.08,86l59-4.76,22.76-55.08a16.36,16.36,0,0,1,30.27,0l22.75,55.08,59,4.76a16.46,16.46,0,0,1,9.37,28.86Z"/>',"f_television-simple":'<path d="M216,64H147.31l34.35-34.34a8,8,0,1,0-11.32-11.32L128,60.69,85.66,18.34A8,8,0,0,0,74.34,29.66L108.69,64H40A16,16,0,0,0,24,80V200a16,16,0,0,0,16,16H216a16,16,0,0,0,16-16V80A16,16,0,0,0,216,64Zm0,136H40V80H216V200ZM200,100v80a4,4,0,0,1-4,4H60a4,4,0,0,1-4-4V100a4,4,0,0,1,4-4H196A4,4,0,0,1,200,100Z"/>',"f_warning-circle":'<path d="M128,24A104,104,0,1,0,232,128,104.11,104.11,0,0,0,128,24Zm-8,56a8,8,0,0,1,16,0v56a8,8,0,0,1-16,0Zm8,104a12,12,0,1,1,12-12A12,12,0,0,1,128,184Z"/>',"r_arrow-counter-clockwise":'<path d="M224,128a96,96,0,0,1-94.71,96H128A95.38,95.38,0,0,1,62.1,197.8a8,8,0,0,1,11-11.63A80,80,0,1,0,71.43,71.39a3.07,3.07,0,0,1-.26.25L44.59,96H72a8,8,0,0,1,0,16H24a8,8,0,0,1-8-8V56a8,8,0,0,1,16,0V85.8L60.25,60A96,96,0,0,1,224,128Z"/>',"r_arrows-clockwise":'<path d="M224,48V96a8,8,0,0,1-8,8H168a8,8,0,0,1,0-16h28.69L182.06,73.37a79.56,79.56,0,0,0-56.13-23.43h-.45A79.52,79.52,0,0,0,69.59,72.71,8,8,0,0,1,58.41,61.27a96,96,0,0,1,135,.79L208,76.69V48a8,8,0,0,1,16,0ZM186.41,183.29a80,80,0,0,1-112.47-.66L59.31,168H88a8,8,0,0,0,0-16H40a8,8,0,0,0-8,8v48a8,8,0,0,0,16,0V179.31l14.63,14.63A95.43,95.43,0,0,0,130,222.06h.53a95.36,95.36,0,0,0,67.07-27.33,8,8,0,0,0-11.18-11.44Z"/>',"r_caret-down":'<path d="M213.66,101.66l-80,80a8,8,0,0,1-11.32,0l-80-80A8,8,0,0,1,53.66,90.34L128,164.69l74.34-74.35a8,8,0,0,1,11.32,11.32Z"/>',"r_caret-left":'<path d="M165.66,202.34a8,8,0,0,1-11.32,11.32l-80-80a8,8,0,0,1,0-11.32l80-80a8,8,0,0,1,11.32,11.32L91.31,128Z"/>',"r_caret-right":'<path d="M181.66,133.66l-80,80a8,8,0,0,1-11.32-11.32L164.69,128,90.34,53.66a8,8,0,0,1,11.32-11.32l80,80A8,8,0,0,1,181.66,133.66Z"/>',"r_check":'<path d="M229.66,77.66l-128,128a8,8,0,0,1-11.32,0l-56-56a8,8,0,0,1,11.32-11.32L96,188.69,218.34,66.34a8,8,0,0,1,11.32,11.32Z"/>',"r_copy":'<path d="M216,32H88a8,8,0,0,0-8,8V80H40a8,8,0,0,0-8,8V216a8,8,0,0,0,8,8H168a8,8,0,0,0,8-8V176h40a8,8,0,0,0,8-8V40A8,8,0,0,0,216,32ZM160,208H48V96H160Zm48-48H176V88a8,8,0,0,0-8-8H96V48H208Z"/>',"r_dots-six-vertical":'<path d="M104,60A12,12,0,1,1,92,48,12,12,0,0,1,104,60Zm60,12a12,12,0,1,0-12-12A12,12,0,0,0,164,72ZM92,116a12,12,0,1,0,12,12A12,12,0,0,0,92,116Zm72,0a12,12,0,1,0,12,12A12,12,0,0,0,164,116ZM92,184a12,12,0,1,0,12,12A12,12,0,0,0,92,184Zm72,0a12,12,0,1,0,12,12A12,12,0,0,0,164,184Z"/>',"r_dots-three":'<path d="M140,128a12,12,0,1,1-12-12A12,12,0,0,1,140,128Zm56-12a12,12,0,1,0,12,12A12,12,0,0,0,196,116ZM60,116a12,12,0,1,0,12,12A12,12,0,0,0,60,116Z"/>',"r_download-simple":'<path d="M224,144v64a8,8,0,0,1-8,8H40a8,8,0,0,1-8-8V144a8,8,0,0,1,16,0v56H208V144a8,8,0,0,1,16,0Zm-101.66,5.66a8,8,0,0,0,11.32,0l40-40a8,8,0,0,0-11.32-11.32L136,124.69V32a8,8,0,0,0-16,0v92.69L93.66,98.34a8,8,0,0,0-11.32,11.32Z"/>',"r_eye":'<path d="M247.31,124.76c-.35-.79-8.82-19.58-27.65-38.41C194.57,61.26,162.88,48,128,48S61.43,61.26,36.34,86.35C17.51,105.18,9,124,8.69,124.76a8,8,0,0,0,0,6.5c.35.79,8.82,19.57,27.65,38.4C61.43,194.74,93.12,208,128,208s66.57-13.26,91.66-38.34c18.83-18.83,27.3-37.61,27.65-38.4A8,8,0,0,0,247.31,124.76ZM128,192c-30.78,0-57.67-11.19-79.93-33.25A133.47,133.47,0,0,1,25,128,133.33,133.33,0,0,1,48.07,97.25C70.33,75.19,97.22,64,128,64s57.67,11.19,79.93,33.25A133.46,133.46,0,0,1,231.05,128C223.84,141.46,192.43,192,128,192Zm0-112a48,48,0,1,0,48,48A48.05,48.05,0,0,0,128,80Zm0,80a32,32,0,1,1,32-32A32,32,0,0,1,128,160Z"/>',"r_eye-slash":'<path d="M53.92,34.62A8,8,0,1,0,42.08,45.38L61.32,66.55C25,88.84,9.38,123.2,8.69,124.76a8,8,0,0,0,0,6.5c.35.79,8.82,19.57,27.65,38.4C61.43,194.74,93.12,208,128,208a127.11,127.11,0,0,0,52.07-10.83l22,24.21a8,8,0,1,0,11.84-10.76Zm47.33,75.84,41.67,45.85a32,32,0,0,1-41.67-45.85ZM128,192c-30.78,0-57.67-11.19-79.93-33.25A133.16,133.16,0,0,1,25,128c4.69-8.79,19.66-33.39,47.35-49.38l18,19.75a48,48,0,0,0,63.66,70l14.73,16.2A112,112,0,0,1,128,192Zm6-95.43a8,8,0,0,1,3-15.72,48.16,48.16,0,0,1,38.77,42.64,8,8,0,0,1-7.22,8.71,6.39,6.39,0,0,1-.75,0,8,8,0,0,1-8-7.26A32.09,32.09,0,0,0,134,96.57Zm113.28,34.69c-.42.94-10.55,23.37-33.36,43.8a8,8,0,1,1-10.67-11.92A132.77,132.77,0,0,0,231.05,128a133.15,133.15,0,0,0-23.12-30.77C185.67,75.19,158.78,64,128,64a118.37,118.37,0,0,0-19.36,1.57A8,8,0,1,1,106,49.79,134,134,0,0,1,128,48c34.88,0,66.57,13.26,91.66,38.35,18.83,18.83,27.3,37.62,27.65,38.41A8,8,0,0,1,247.31,131.26Z"/>',"r_folder":'<path d="M216,72H131.31L104,44.69A15.86,15.86,0,0,0,92.69,40H40A16,16,0,0,0,24,56V200.62A15.4,15.4,0,0,0,39.38,216H216.89A15.13,15.13,0,0,0,232,200.89V88A16,16,0,0,0,216,72ZM40,56H92.69l16,16H40ZM216,200H40V88H216Z"/>',"r_gear-six":'<path d="M128,80a48,48,0,1,0,48,48A48.05,48.05,0,0,0,128,80Zm0,80a32,32,0,1,1,32-32A32,32,0,0,1,128,160Zm109.94-52.79a8,8,0,0,0-3.89-5.4l-29.83-17-.12-33.62a8,8,0,0,0-2.83-6.08,111.91,111.91,0,0,0-36.72-20.67,8,8,0,0,0-6.46.59L128,41.85,97.88,25a8,8,0,0,0-6.47-.6A112.1,112.1,0,0,0,54.73,45.15a8,8,0,0,0-2.83,6.07l-.15,33.65-29.83,17a8,8,0,0,0-3.89,5.4,106.47,106.47,0,0,0,0,41.56,8,8,0,0,0,3.89,5.4l29.83,17,.12,33.62a8,8,0,0,0,2.83,6.08,111.91,111.91,0,0,0,36.72,20.67,8,8,0,0,0,6.46-.59L128,214.15,158.12,231a7.91,7.91,0,0,0,3.9,1,8.09,8.09,0,0,0,2.57-.42,112.1,112.1,0,0,0,36.68-20.73,8,8,0,0,0,2.83-6.07l.15-33.65,29.83-17a8,8,0,0,0,3.89-5.4A106.47,106.47,0,0,0,237.94,107.21Zm-15,34.91-28.57,16.25a8,8,0,0,0-3,3c-.58,1-1.19,2.06-1.81,3.06a7.94,7.94,0,0,0-1.22,4.21l-.15,32.25a95.89,95.89,0,0,1-25.37,14.3L134,199.13a8,8,0,0,0-3.91-1h-.19c-1.21,0-2.43,0-3.64,0a8.08,8.08,0,0,0-4.1,1l-28.84,16.1A96,96,0,0,1,67.88,201l-.11-32.2a8,8,0,0,0-1.22-4.22c-.62-1-1.23-2-1.8-3.06a8.09,8.09,0,0,0-3-3.06l-28.6-16.29a90.49,90.49,0,0,1,0-28.26L61.67,97.63a8,8,0,0,0,3-3c.58-1,1.19-2.06,1.81-3.06a7.94,7.94,0,0,0,1.22-4.21l.15-32.25a95.89,95.89,0,0,1,25.37-14.3L122,56.87a8,8,0,0,0,4.1,1c1.21,0,2.43,0,3.64,0a8.08,8.08,0,0,0,4.1-1l28.84-16.1A96,96,0,0,1,188.12,55l.11,32.2a8,8,0,0,0,1.22,4.22c.62,1,1.23,2,1.8,3.06a8.09,8.09,0,0,0,3,3.06l28.6,16.29A90.49,90.49,0,0,1,222.9,142.12Z"/>',"r_hard-drives":'<path d="M208,136H48a16,16,0,0,0-16,16v48a16,16,0,0,0,16,16H208a16,16,0,0,0,16-16V152A16,16,0,0,0,208,136Zm0,64H48V152H208v48Zm0-160H48A16,16,0,0,0,32,56v48a16,16,0,0,0,16,16H208a16,16,0,0,0,16-16V56A16,16,0,0,0,208,40Zm0,64H48V56H208v48ZM192,80a12,12,0,1,1-12-12A12,12,0,0,1,192,80Zm0,96a12,12,0,1,1-12-12A12,12,0,0,1,192,176Z"/>',"r_image":'<path d="M216,40H40A16,16,0,0,0,24,56V200a16,16,0,0,0,16,16H216a16,16,0,0,0,16-16V56A16,16,0,0,0,216,40Zm0,16V158.75l-26.07-26.06a16,16,0,0,0-22.63,0l-20,20-44-44a16,16,0,0,0-22.62,0L40,149.37V56ZM40,172l52-52,80,80H40Zm176,28H194.63l-36-36,20-20L216,181.38V200ZM144,100a12,12,0,1,1,12,12A12,12,0,0,1,144,100Z"/>',"r_link-simple":'<path d="M165.66,90.34a8,8,0,0,1,0,11.32l-64,64a8,8,0,0,1-11.32-11.32l64-64A8,8,0,0,1,165.66,90.34ZM215.6,40.4a56,56,0,0,0-79.2,0L106.34,70.45a8,8,0,0,0,11.32,11.32l30.06-30a40,40,0,0,1,56.57,56.56l-30.07,30.06a8,8,0,0,0,11.31,11.32L215.6,119.6a56,56,0,0,0,0-79.2ZM138.34,174.22l-30.06,30.06a40,40,0,1,1-56.56-56.57l30.05-30.05a8,8,0,0,0-11.32-11.32L40.4,136.4a56,56,0,0,0,79.2,79.2l30.06-30.07a8,8,0,0,0-11.32-11.31Z"/>',"r_list-bullets":'<path d="M80,64a8,8,0,0,1,8-8H216a8,8,0,0,1,0,16H88A8,8,0,0,1,80,64Zm136,56H88a8,8,0,0,0,0,16H216a8,8,0,0,0,0-16Zm0,64H88a8,8,0,0,0,0,16H216a8,8,0,0,0,0-16ZM44,52A12,12,0,1,0,56,64,12,12,0,0,0,44,52Zm0,64a12,12,0,1,0,12,12A12,12,0,0,0,44,116Zm0,64a12,12,0,1,0,12,12A12,12,0,0,0,44,180Z"/>',"r_magnifying-glass":'<path d="M229.66,218.34l-50.07-50.06a88.11,88.11,0,1,0-11.31,11.31l50.06,50.07a8,8,0,0,0,11.32-11.32ZM40,112a72,72,0,1,1,72,72A72.08,72.08,0,0,1,40,112Z"/>',"r_minus":'<path d="M224,128a8,8,0,0,1-8,8H40a8,8,0,0,1,0-16H216A8,8,0,0,1,224,128Z"/>',"r_palette":'<path d="M200.77,53.89A103.27,103.27,0,0,0,128,24h-1.07A104,104,0,0,0,24,128c0,43,26.58,79.06,69.36,94.17A32,32,0,0,0,136,192a16,16,0,0,1,16-16h46.21a31.81,31.81,0,0,0,31.2-24.88,104.43,104.43,0,0,0,2.59-24A103.28,103.28,0,0,0,200.77,53.89Zm13,93.71A15.89,15.89,0,0,1,198.21,160H152a32,32,0,0,0-32,32,16,16,0,0,1-21.31,15.07C62.49,194.3,40,164,40,128a88,88,0,0,1,87.09-88h.9a88.35,88.35,0,0,1,88,87.25A88.86,88.86,0,0,1,213.81,147.6ZM140,76a12,12,0,1,1-12-12A12,12,0,0,1,140,76ZM96,100A12,12,0,1,1,84,88,12,12,0,0,1,96,100Zm0,56a12,12,0,1,1-12-12A12,12,0,0,1,96,156Zm88-56a12,12,0,1,1-12-12A12,12,0,0,1,184,100Z"/>',"r_pencil-simple":'<path d="M227.31,73.37,182.63,28.68a16,16,0,0,0-22.63,0L36.69,152A15.86,15.86,0,0,0,32,163.31V208a16,16,0,0,0,16,16H92.69A15.86,15.86,0,0,0,104,219.31L227.31,96a16,16,0,0,0,0-22.63ZM92.69,208H48V163.31l88-88L180.69,120ZM192,108.68,147.31,64l24-24L216,84.68Z"/>',"r_play-circle":'<path d="M128,24A104,104,0,1,0,232,128,104.11,104.11,0,0,0,128,24Zm0,192a88,88,0,1,1,88-88A88.1,88.1,0,0,1,128,216Zm48.24-94.78-64-40A8,8,0,0,0,100,88v80a8,8,0,0,0,12.24,6.78l64-40a8,8,0,0,0,0-13.56ZM116,153.57V102.43L156.91,128Z"/>',"r_plugs-connected":'<path d="M237.66,18.34a8,8,0,0,0-11.32,0l-52.4,52.41-5.37-5.38a32.05,32.05,0,0,0-45.26,0L100,88.69l-6.34-6.35A8,8,0,0,0,82.34,93.66L88.69,100,65.37,123.31a32,32,0,0,0,0,45.26l5.38,5.37-52.41,52.4a8,8,0,0,0,11.32,11.32l52.4-52.41,5.37,5.38a32,32,0,0,0,45.26,0L156,167.31l6.34,6.35a8,8,0,0,0,11.32-11.32L167.31,156l23.32-23.31a32,32,0,0,0,0-45.26l-5.38-5.37,52.41-52.4A8,8,0,0,0,237.66,18.34Zm-116.29,161a16,16,0,0,1-22.62,0L76.69,157.25a16,16,0,0,1,0-22.62L100,111.31,144.69,156Zm57.94-57.94L156,144.69,111.31,100l23.32-23.31a16,16,0,0,1,22.62,0l22.06,22A16,16,0,0,1,179.31,121.37ZM88.57,35A8,8,0,0,1,103.43,29l8,20A8,8,0,0,1,96.57,55ZM24.57,93A8,8,0,0,1,35,88.57l20,8A8,8,0,0,1,49,111.43l-20-8A8,8,0,0,1,24.57,93ZM231.43,163a8,8,0,0,1-10.4,4.46l-20-8A8,8,0,1,1,207,144.57l20,8A8,8,0,0,1,231.43,163Zm-64,58.06A8,8,0,0,1,152.57,227l-8-20A8,8,0,0,1,159.43,201Z"/>',"r_plus":'<path d="M224,128a8,8,0,0,1-8,8H136v80a8,8,0,0,1-16,0V136H40a8,8,0,0,1,0-16h80V40a8,8,0,0,1,16,0v80h80A8,8,0,0,1,224,128Z"/>',"r_plus-circle":'<path d="M128,24A104,104,0,1,0,232,128,104.11,104.11,0,0,0,128,24Zm0,192a88,88,0,1,1,88-88A88.1,88.1,0,0,1,128,216Zm48-88a8,8,0,0,1-8,8H136v32a8,8,0,0,1-16,0V136H88a8,8,0,0,1,0-16h32V88a8,8,0,0,1,16,0v32h32A8,8,0,0,1,176,128Z"/>',"r_power":'<path d="M120,128V48a8,8,0,0,1,16,0v80a8,8,0,0,1-16,0Zm60.37-78.7a8,8,0,0,0-8.74,13.4C194.74,77.77,208,101.57,208,128a80,80,0,0,1-160,0c0-26.43,13.26-50.23,36.37-65.3a8,8,0,0,0-8.74-13.4C47.9,67.38,32,96.06,32,128a96,96,0,0,0,192,0C224,96.06,208.1,67.38,180.37,49.3Z"/>',"r_record":'<path d="M128,24A104,104,0,1,0,232,128,104.11,104.11,0,0,0,128,24Zm0,192a88,88,0,1,1,88-88A88.1,88.1,0,0,1,128,216Zm0-160a72,72,0,1,0,72,72A72.08,72.08,0,0,0,128,56Zm0,128a56,56,0,1,1,56-56A56.06,56.06,0,0,1,128,184Z"/>',"r_shield-check":'<path d="M208,40H48A16,16,0,0,0,32,56v56c0,52.72,25.52,84.67,46.93,102.19,23.06,18.86,46,25.26,47,25.53a8,8,0,0,0,4.2,0c1-.27,23.91-6.67,47-25.53C198.48,196.67,224,164.72,224,112V56A16,16,0,0,0,208,40Zm0,72c0,37.07-13.66,67.16-40.6,89.42A129.3,129.3,0,0,1,128,223.62a128.25,128.25,0,0,1-38.92-21.81C61.82,179.51,48,149.3,48,112l0-56,160,0ZM82.34,141.66a8,8,0,0,1,11.32-11.32L112,148.69l50.34-50.35a8,8,0,0,1,11.32,11.32l-56,56a8,8,0,0,1-11.32,0Z"/>',"r_squares-four":'<path d="M104,40H56A16,16,0,0,0,40,56v48a16,16,0,0,0,16,16h48a16,16,0,0,0,16-16V56A16,16,0,0,0,104,40Zm0,64H56V56h48v48Zm96-64H152a16,16,0,0,0-16,16v48a16,16,0,0,0,16,16h48a16,16,0,0,0,16-16V56A16,16,0,0,0,200,40Zm0,64H152V56h48v48Zm-96,32H56a16,16,0,0,0-16,16v48a16,16,0,0,0,16,16h48a16,16,0,0,0,16-16V152A16,16,0,0,0,104,136Zm0,64H56V152h48v48Zm96-64H152a16,16,0,0,0-16,16v48a16,16,0,0,0,16,16h48a16,16,0,0,0,16-16V152A16,16,0,0,0,200,136Zm0,64H152V152h48v48Z"/>',"r_star":'<path d="M239.18,97.26A16.38,16.38,0,0,0,224.92,86l-59-4.76L143.14,26.15a16.36,16.36,0,0,0-30.27,0L90.11,81.23,31.08,86a16.46,16.46,0,0,0-9.37,28.86l45,38.83L53,211.75a16.38,16.38,0,0,0,24.5,17.82L128,198.49l50.53,31.08A16.4,16.4,0,0,0,203,211.75l-13.76-58.07,45-38.83A16.43,16.43,0,0,0,239.18,97.26Zm-15.34,5.47-48.7,42a8,8,0,0,0-2.56,7.91l14.88,62.8a.37.37,0,0,1-.17.48c-.18.14-.23.11-.38,0l-54.72-33.65a8,8,0,0,0-8.38,0L69.09,215.94c-.15.09-.19.12-.38,0a.37.37,0,0,1-.17-.48l14.88-62.8a8,8,0,0,0-2.56-7.91l-48.7-42c-.12-.1-.23-.19-.13-.5s.18-.27.33-.29l63.92-5.16A8,8,0,0,0,103,91.86l24.62-59.61c.08-.17.11-.25.35-.25s.27.08.35.25L153,91.86a8,8,0,0,0,6.75,4.92l63.92,5.16c.15,0,.24,0,.33.29S224,102.63,223.84,102.73Z"/>',"r_television-simple":'<path d="M216,64H147.31l34.35-34.34a8,8,0,1,0-11.32-11.32L128,60.69,85.66,18.34A8,8,0,0,0,74.34,29.66L108.69,64H40A16,16,0,0,0,24,80V200a16,16,0,0,0,16,16H216a16,16,0,0,0,16-16V80A16,16,0,0,0,216,64Zm0,136H40V80H216V200Z"/>',"r_trash":'<path d="M216,48H176V40a24,24,0,0,0-24-24H104A24,24,0,0,0,80,40v8H40a8,8,0,0,0,0,16h8V208a16,16,0,0,0,16,16H192a16,16,0,0,0,16-16V64h8a8,8,0,0,0,0-16ZM96,40a8,8,0,0,1,8-8h48a8,8,0,0,1,8,8v8H96Zm96,168H64V64H192ZM112,104v64a8,8,0,0,1-16,0V104a8,8,0,0,1,16,0Zm48,0v64a8,8,0,0,1-16,0V104a8,8,0,0,1,16,0Z"/>',"r_upload-simple":'<path d="M224,144v64a8,8,0,0,1-8,8H40a8,8,0,0,1-8-8V144a8,8,0,0,1,16,0v56H208V144a8,8,0,0,1,16,0ZM93.66,77.66,120,51.31V144a8,8,0,0,0,16,0V51.31l26.34,26.35a8,8,0,0,0,11.32-11.32l-40-40a8,8,0,0,0-11.32,0l-40,40A8,8,0,0,0,93.66,77.66Z"/>',"r_wifi-slash":'<path d="M213.92,210.62a8,8,0,1,1-11.84,10.76l-52-57.15a60,60,0,0,0-57.41,7.24,8,8,0,1,1-9.42-12.93A75.43,75.43,0,0,1,128,144c1.28,0,2.55,0,3.82.1L104.9,114.49A108,108,0,0,0,61,135.31,8,8,0,0,1,49.73,134,8,8,0,0,1,51,122.77a124.27,124.27,0,0,1,41.71-21.66L69.37,75.4a155.43,155.43,0,0,0-40.29,24A8,8,0,0,1,18.92,87,171.87,171.87,0,0,1,58,62.86L42.08,45.38A8,8,0,1,1,53.92,34.62ZM128,192a12,12,0,1,0,12,12A12,12,0,0,0,128,192ZM237.08,87A172.3,172.3,0,0,0,106,49.4a8,8,0,1,0,2,15.87A158.33,158.33,0,0,1,128,64a156.25,156.25,0,0,1,98.92,35.37A8,8,0,0,0,237.08,87ZM195,135.31a8,8,0,0,0,11.24-1.3,8,8,0,0,0-1.3-11.24,124.25,124.25,0,0,0-51.73-24.2A8,8,0,1,0,150,114.24,108.12,108.12,0,0,1,195,135.31Z"/>',"r_x":'<path d="M205.66,194.34a8,8,0,0,1-11.32,11.32L128,139.31,61.66,205.66a8,8,0,0,1-11.32-11.32L116.69,128,50.34,61.66A8,8,0,0,1,61.66,50.34L128,116.69l66.34-66.35a8,8,0,0,1,11.32,11.32L139.31,128Z"/>',"r_lock-simple":'<path d="M208,80H176V56a48,48,0,0,0-96,0V80H48A16,16,0,0,0,32,96V208a16,16,0,0,0,16,16H208a16,16,0,0,0,16-16V96A16,16,0,0,0,208,80ZM96,56a32,32,0,0,1,64,0V80H96ZM208,208H48V96H208V208Z"/>',"f_lock-simple":'<path d="M208,80H176V56a48,48,0,0,0-96,0V80H48A16,16,0,0,0,32,96V208a16,16,0,0,0,16,16H208a16,16,0,0,0,16-16V96A16,16,0,0,0,208,80ZM96,56a32,32,0,0,1,64,0V80H96Z"/>',"r_puzzle-piece":'<path d="M220.27,158.54a8,8,0,0,0-7.7-.46,20,20,0,1,1,0-36.16A8,8,0,0,0,224,114.69V72a16,16,0,0,0-16-16H171.78a35.36,35.36,0,0,0,.22-4,36.11,36.11,0,0,0-11.36-26.24,36,36,0,0,0-60.55,23.62,36.56,36.56,0,0,0,.14,6.62H64A16,16,0,0,0,48,72v32.22a35.36,35.36,0,0,0-4-.22,36.12,36.12,0,0,0-26.24,11.36,35.7,35.7,0,0,0-9.69,27,36.08,36.08,0,0,0,33.31,33.6,35.68,35.68,0,0,0,6.62-.14V208a16,16,0,0,0,16,16H208a16,16,0,0,0,16-16V165.31A8,8,0,0,0,220.27,158.54ZM208,208H64V165.31a8,8,0,0,0-11.43-7.23,20,20,0,1,1,0-36.16A8,8,0,0,0,64,114.69V72h46.69a8,8,0,0,0,7.23-11.43,20,20,0,1,1,36.16,0A8,8,0,0,0,161.31,72H208v32.23a35.68,35.68,0,0,0-6.62-.14A36,36,0,0,0,204,176a35.36,35.36,0,0,0,4-.22Z"/>',"r_film-slate":'<path d="M216,104H102.09L210,75.51a8,8,0,0,0,5.68-9.84l-8.16-30a15.93,15.93,0,0,0-19.42-11.13L35.81,64.74a15.75,15.75,0,0,0-9.7,7.4,15.51,15.51,0,0,0-1.55,12L32,111.56c0,.14,0,.29,0,.44v88a16,16,0,0,0,16,16H208a16,16,0,0,0,16-16V112A8,8,0,0,0,216,104ZM192.16,40l6,22.07-22.62,6L147.42,51.83Zm-66.69,17.6,28.12,16.24-36.94,9.75L88.53,67.37Zm-79.4,44.62-6-22.08,26.5-7L94.69,89.4ZM208,200H48V120H208v80Z"/>',"r_info":'<path d="M128,24A104,104,0,1,0,232,128,104.11,104.11,0,0,0,128,24Zm0,192a88,88,0,1,1,88-88A88.1,88.1,0,0,1,128,216Zm16-40a8,8,0,0,1-8,8,16,16,0,0,1-16-16V128a8,8,0,0,1,0-16,16,16,0,0,1,16,16v40A8,8,0,0,1,144,176ZM112,84a12,12,0,1,1,12,12A12,12,0,0,1,112,84Z"/>',"r_key":'<path d="M216.57,39.43A80,80,0,0,0,83.91,120.78L28.69,176A15.86,15.86,0,0,0,24,187.31V216a16,16,0,0,0,16,16H72a8,8,0,0,0,8-8V208H96a8,8,0,0,0,8-8V184h16a8,8,0,0,0,5.66-2.34l9.56-9.57A79.73,79.73,0,0,0,160,176h.1A80,80,0,0,0,216.57,39.43ZM224,98.1c-1.09,34.09-29.75,61.86-63.89,61.9H160a63.7,63.7,0,0,1-23.65-4.51,8,8,0,0,0-8.84,1.68L116.69,168H96a8,8,0,0,0-8,8v16H72a8,8,0,0,0-8,8v16H40V187.31l58.83-58.82a8,8,0,0,0,1.68-8.84A63.72,63.72,0,0,1,96,95.92c0-34.14,27.81-62.8,61.9-63.89A64,64,0,0,1,224,98.1ZM192,76a12,12,0,1,1-12-12A12,12,0,0,1,192,76Z"/>'};
          function icon(name){
            return '<svg class="i" viewBox="0 0 256 256" aria-hidden="true">' + (IC[name] || '') + '</svg>';
          }
          // <i data-i="…" class="…"> placeholders become the svg, keeping their classes.
          function paintIcons(root){
            var nodes = (root || document).querySelectorAll('i[data-i]');
            for (var i = 0; i < nodes.length; i++) {
              var n = nodes[i];
              var holder = document.createElement('span');
              holder.innerHTML = icon(n.getAttribute('data-i'));
              var svg = holder.firstChild;
              if (n.className) svg.setAttribute('class', 'i ' + n.className);
              if (n.id) svg.id = n.id;
              n.replaceWith(svg);
            }
          }
          function iconEl(name, cls){
            var holder = document.createElement('span');
            holder.innerHTML = icon(name);
            var svg = holder.firstChild;
            if (cls) svg.setAttribute('class', 'i ' + cls);
            return svg;
          }

          var el = function(id){ return document.getElementById(id); };

          // ---- Talking to the TV ------------------------------------------------------------
          function withToken(path){ return path + (path.indexOf('?') >= 0 ? '&' : '?') + 't=' + encodeURIComponent(token); }
          // A 404 means the token is gone (the TV closed the window); no answer at all means the
          // server is gone. Either way this page is dead: say so instead of failing quietly.
          function check(r){
            if (r.status === 404) { showClosed(); throw new Error('closed'); }
            if (!r.ok) throw new Error('HTTP ' + r.status);
            return r.json();
          }
          function gone(e){ if (e instanceof TypeError) probe(); throw e; }
          function getJson(path){ return fetch(withToken(path)).then(check, gone); }
          function post(path, bodyObj){
            return fetch(withToken(path), {
              method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(bodyObj)
            }).then(check, gone);
          }
          function probe(){
            fetch(withToken('/info')).then(function(r){ if (r.status === 404) showClosed(); }, showClosed);
          }
          function showClosed(){ el('closed').hidden = false; }
          document.addEventListener('visibilitychange', function(){ if (!document.hidden) probe(); });
          var UNREACH = "Couldn't reach the TV — still on the same wifi?";

          var statusTimer = null;
          // A message without a kind ("Merging…") is work in progress: it stays up until the answer replaces it.
          function setStatus(msg, kind){
            var s = el('status');
            s.innerHTML = '';
            if (kind) s.appendChild(iconEl(kind === 'err' ? 'f_warning-circle' : 'f_check-circle'));
            var span = document.createElement('span'); span.textContent = t(msg); s.appendChild(span);
            s.className = 'show ' + (kind || '');
            if (statusTimer) clearTimeout(statusTimer);
            statusTimer = kind ? setTimeout(function(){ s.className = kind; }, 2600) : null;
          }
          function failed(){ setStatus(UNREACH, 'err'); }

          // Yes/no in MyTV's style instead of the browser's grey box. Resolves true on yes.
          function ask(title, text, yes, danger, input){
            return new Promise(function(done){
              el('askField').hidden = input == null;
              if (input != null) { el('askInput').value = input.value || ''; el('askInput').placeholder = input.placeholder || ''; }
              el('askTitle').textContent = title;
              el('askText').textContent = text;
              var y = el('askYes'); y.textContent = yes;
              y.className = 'pill ' + (danger ? 'danger' : 'go');
              el('ask').hidden = false;
              function close(v){ el('ask').hidden = true; y.onclick = null; el('askNo').onclick = null; done(v); }
              y.onclick = function(){ close(input != null ? el('askInput').value.trim() : true); };
              if (input != null) setTimeout(function(){ el('askInput').focus(); el('askInput').select(); }, 50);
              el('askNo').onclick = function(){ close(false); };
            });
          }

          // ---- Language ----------------------------------------------------------------------
          // English is written in place; a phone set to Italian gets these. Static text in the page is
          // swapped once at load ([translatePage]); text built later goes through t().
          var IT = {
            "MyTV": "MyTV",
            "Connected to": "Collegato a",
            "Settings": "Impostazioni",
            "Sources": "Sorgenti",
            "Channels": "Canali",
            "Recordings": "Registrazioni",
            "System": "Sistema",
            "Group": "Gruppo",
            "Appearance": "Aspetto",
            "Playback": "Riproduzione",
            "How MyTV looks on the TV.": "Come si vede MyTV sulla TV.",
            "Quality, feeds and what to do when a channel stalls.": "Qualità, flussi e cosa fare quando un canale si blocca.",
            "What to download": "Cosa scaricare",
            "Content": "Contenuti",
            "Switch off what you don't use and syncing gets faster. You can switch it back on any time.": "Disattiva ciò che non usi per sincronizzare più velocemente. Puoi riattivarlo in qualsiasi momento.",
            "Live TV": "TV in diretta",
            "Films": "Film",
            "Series": "Serie",
            "Refresh the catalogue now": "Aggiorna il catalogo ora",
            "Download channels, films and series again from every provider": "Riscarica canali, film e serie da tutti i fornitori",
            "Refreshing the catalogue…": "Aggiorno il catalogo…",
            "Guide": "Guida",
            "TV guide": "Guida TV",
            "Guide sources and free XMLTV feeds": "Sorgenti guida e feed XMLTV gratuiti",
            "Add your own guide (XMLTV URL)": "Aggiungi la tua guida (URL XMLTV)",
            "Add guide": "Aggiungi guida",
            "Download now": "Scarica ora",
            "Downloading the guides…": "Scarico le guide…",
            "{0} of {1} on": "{0} di {1} accese",
            "Built in": "Integrata",
            "From the provider": "Dal fornitore",
            "Yours": "Tua",
            "Remove": "Rimuovi",
            "Remove guide": "Rimuovi guida",
            "Remove “{0}” and its programmes?": "Rimuovere “{0}” e i suoi programmi?",
            "Edit": "Modifica",
            "Switch on": "Attiva",
            "Disable": "Disattiva",
            "Disabled": "Disattivato",
            "Stream format": "Formato dello stream",
            "Remove provider": "Rimuovi fornitore",
            "Remove “{0}”? Its channels, films and series leave the TV.": "Rimuovere “{0}”? I suoi canali, film e serie spariscono dalla TV.",
            "Edit provider": "Modifica fornitore",
            "Save & reload channels": "Salva e ricarica i canali",
            "No providers yet.": "Ancora nessun fornitore.",
            "Categories": "Categorie",
            "Switch off whole categories you never watch": "Spegni le categorie intere che non guardi mai",
            "Italian only": "Solo italiano",
            "Switches off live categories in other languages, even ones the provider adds later.": "Spegne tutte le categorie live in altre lingue, anche quelle che il fornitore aggiunge dopo.",
            "International sport": "Sport internazionale",
            "ESPN+, NBA/NHL/MLB Pass, NCAA, PPV, beIN… with foreign commentary.": "ESPN+, NBA/NHL/MLB Pass, NCAA, PPV, beIN… con commento straniero.",
            "Switched on — it comes back with the next refresh, in a minute.": "Accesa: torna con il prossimo aggiornamento, tra un minuto.",
            "Switched off": "Spenta",
            "{0} more — use the search": "Altre {0}: usa la ricerca",
            "Pick": "Scegli",
            "Providers and VPN. With a real keyboard instead of the remote.": "Fornitori e VPN. Con una tastiera vera invece del telecomando.",
            "Providers": "Fornitori",
            "Network": "Rete",
            "Add a provider": "Aggiungi fornitore",
            "Xtream, M3U or Stalker portal": "Xtream, M3U o portale Stalker",
            "Name (optional)": "Nome (facoltativo)",
            "My provider": "Il mio fornitore",
            "Server address": "Indirizzo del server",
            "Playlist URL": "Indirizzo della playlist",
            "Portal URL": "Indirizzo del portale",
            "Username": "Nome utente",
            "MAC address": "Indirizzo MAC",
            "Your login stays on the TV.": "I dati di accesso restano sulla TV.",
            "Add & load channels": "Aggiungi e carica i canali",
            "Test": "Prova",
            "Use the VPN": "Usa la VPN",
            "A WireGuard tunnel inside the app only: nothing else on the TV goes through it.": "Un tunnel WireGuard solo dentro l'app: il resto della TV non ci passa.",
            "NordVPN token or WireGuard configuration": "Token NordVPN o configurazione WireGuard",
            "NordVPN access token, or the whole [Interface]/[Peer] file": "Token di accesso NordVPN, o tutto il file [Interface]/[Peer]",
            "Save": "Salva",
            "Set — paste a new one to replace it": "Impostato: incollane uno nuovo per sostituirlo",
            "Not set": "Non impostato",
            "On": "Accesa",
            "Off": "Spenta",
            "Changes reach the TV the moment you make them.": "Le modifiche arrivano subito sulla TV.",
            "Filter groups…": "Cerca un gruppo…",
            "Groups": "Gruppi",
            "In the TV's order. Hold the dots and drag to move a group; tap one to open it.": "Nell'ordine della TV. Tieni premuti i puntini e trascina per spostare un gruppo; toccalo per aprirlo.",
            "Switched-off groups": "Gruppi spenti",
            "Switched-off groups ({0})": "Gruppi spenti ({0})",
            "Their channels are not on the TV": "I loro canali non sono sulla TV",
            "Filter…": "Cerca…",
            "Merges": "Unioni",
            "Duplicate channels": "Possibili doppioni",
            "Merge or ignore, one pair at a time": "Unisci o ignora, una coppia alla volta",
            "Channels that look like the same one under two names. Merged, they are one row on the TV, even after refreshes.": "Canali che sembrano lo stesso con due nomi. Uniti diventano una riga sola sulla TV, anche dopo gli aggiornamenti.",
            "Merged channels": "Canali uniti",
            "Logos": "Loghi",
            "Where channel and group logos come from": "Da dove arrivano i loghi di canali e gruppi",
            "Channel logos": "Loghi dei canali",
            "Provider only": "Solo fornitore",
            "Provider, then outside": "Fornitore, poi esterni",
            "Outside, then provider": "Esterni, poi fornitore",
            "Outside logos are your logo pack, then the free TV guides' ones. A logo picked by hand always wins.": "I loghi esterni sono il tuo pacchetto loghi, poi quelli delle guide TV gratuite. Il logo scelto a mano vince sempre.",
            "Group logos from outside": "Loghi dei gruppi esterni",
            "Broadcaster logos and flags beside the groups": "Loghi delle emittenti e bandiere accanto ai gruppi",
            "Logo pack address": "Indirizzo del pacchetto loghi",
            "Save & load": "Salva e carica",
            "{0} names in the pack": "{0} nomi nel pacchetto",
            "Could not load the pack: {0}": "Pacchetto non caricato: {0}",
            "Loading…": "Caricamento…",
            "Saved": "Salvato sulla TV",
            "Tap a name to rename it. Star = favourite, eye = show/hide, dots = merge, hold and drag to move.": "Tocca il nome per rinominarlo. Stella = preferito, occhio = mostra/nascondi, puntini = unisci, tieni premuto e trascina per spostare.",
            "Save recordings on a network drive.": "Salva le registrazioni su un disco di rete.",
            "Network drive": "Disco di rete",
            "Server (IP address)": "Server (indirizzo IP)",
            "Share": "Cartella condivisa",
            "Folder (optional)": "Sottocartella (facoltativa)",
            "(leave blank)": "(lascia vuoto)",
            "The password stays on the TV.": "La password resta sulla TV.",
            "Test connection": "Prova",
            "Save & use NAS": "Salva e usa il NAS",
            "Not set up": "Non impostato",
            "In use": "In uso",
            "Back up and restore what you set on this TV.": "Salva e ripristina quello che hai impostato su questa TV.",
            "Backup": "Backup",
            "Download settings": "Scarica le impostazioni",
            "Settings, guide feeds, merges and order. Never your provider login, NAS password or TMDB key.": "Impostazioni, guide TV, unioni e ordine. Mai l'accesso del fornitore, la password del NAS o la chiave TMDB.",
            "Restore from a file": "Ripristina da un file",
            "A file downloaded from MyTV": "Un file scaricato da MyTV",
            "Channel merges": "Unioni dei canali",
            "Playback, quality, look, categories, guide feeds…": "Riproduzione, qualità, aspetto, categorie, guide TV…",
            "Import": "Importa",
            "This page is served by your television, over your own network — there is no MyTV account and no MyTV server. Nothing you change here leaves your home.": "Questa pagina arriva dalla tua TV, sulla tua rete: niente account né server MyTV. Quello che cambi qui non esce di casa.",
            "Search every channel…": "Cerca tra tutti i canali…",
            "Cancel": "Annulla",
            "Connection closed": "Collegamento chiuso",
            "The TV is no longer sharing its settings. Open “Manage from your phone” on the TV again and scan the new QR code.": "La TV non condivide più le impostazioni. Riapri “Gestisci dal telefono” sulla TV e scansiona il nuovo QR.",
            "Couldn't reach the TV — still on the same wifi?": "Non raggiungo la TV: sei ancora sulla stessa rete wifi?",
            "No channels yet — add a provider in Sources to get started.": "Ancora nessun canale: aggiungi un fornitore in Sorgenti.",
            "Favourites": "Preferiti",
            "{0} channels": "{0} canali",
            "No groups match that.": "Nessun gruppo trovato.",
            "Group order saved": "Ordine dei gruppi salvato",
            "Turn on": "Accendi",
            "Turned on — the TV is reloading its channels, back in a minute.": "Acceso: la TV ricarica i canali, torna tra un minuto.",
            "Switch off": "Spegni",
            "Switch group off": "Spegni il gruppo",
            "Switch off “{0}”? Its channels leave the TV until you turn it back on (under Switched-off groups).": "Spegnere “{0}”? I suoi canali spariscono dalla TV finché non lo riaccendi (in Gruppi spenti).",
            "Group switched off": "Gruppo spento",
            "Merge into…": "Unisci a…",
            "Rename": "Rinomina",
            "Rename group": "Rinomina gruppo",
            "The name the TV shows for this group.": "Il nome con cui la TV mostra questo gruppo.",
            "Provider name: “{0}”. Leave it empty to go back to it.": "Nome del fornitore: “{0}”. Lascialo vuoto per tornare a quello.",
            "Name reset": "Nome ripristinato",
            "Merge “{0}” into…": "Unisci “{0}” a…",
            "Merge “{0}” into “{1}”? Its channels show under “{1}”.": "Unire “{0}” a “{1}”? I suoi canali compariranno in “{1}”.",
            "Merge groups": "Unisci gruppi",
            "Merged into {0}": "Unito a {0}",
            "Includes “{0}”": "Contiene “{0}”",
            "Separate": "Separa",
            "Separated": "Separato",
            "No channels in this group.": "Nessun canale in questo gruppo.",
            "Hidden": "Nascosto",
            "Favourited": "Aggiunto ai preferiti",
            "Unfavourited": "Tolto dai preferiti",
            "Hidden from the TV": "Nascosto dalla TV",
            "Showing on the TV": "Di nuovo visibile sulla TV",
            "Renamed": "Rinominato",
            "Order saved": "Ordine salvato",
            "Merge “{0}” with…": "Unisci “{0}” a…",
            "Type at least 2 letters to search every channel.": "Scrivi almeno 2 lettere per cercare tra tutti i canali.",
            "This channel can't be merged.": "Questo canale non si può unire.",
            "Merge channels": "Unisci canali",
            "Merge “{0}” into “{1}”? They become one channel called “{1}”.": "Unire “{0}” a “{1}”? Diventano un solo canale chiamato “{1}”.",
            "Merge": "Unisci",
            "Merging… (takes a few seconds)": "Unisco… (qualche secondo)",
            "Merged": "Uniti",
            "Looking for duplicates…": "Cerco i doppioni…",
            "No likely duplicates right now.": "Nessun doppione probabile per ora.",
            "Ignore": "Ignora",
            "Ignored": "Ignorato",
            "Separating…": "Separo…",
            "Connected to the NAS — recordings will save there.": "Collegato al NAS: le registrazioni andranno lì.",
            "Couldn't reach the NAS: {0}": "Non raggiungo il NAS: {0}",
            "check the details": "controlla i dati",
            "Server and share are required.": "Server e cartella condivisa sono obbligatori.",
            "Saving & testing…": "Salvo e provo…",
            "Testing…": "Provo…",
            "•••• (unchanged)": "•••• (invariata)",
            "Enter the URL.": "Inserisci l'indirizzo.",
            "Username and password are required.": "Nome utente e password sono obbligatori.",
            "A MAC address is required.": "Serve l'indirizzo MAC.",
            "Looks good.": "Tutto ok.",
            "Test failed": "Prova non riuscita",
            "Adding & loading channels…": "Aggiungo e carico i canali…",
            "Added — {0} channels loaded.": "Aggiunto: {0} canali caricati.",
            "Could not add the provider": "Non sono riuscito ad aggiungere il fornitore",
            "This isn't a MyTV settings file.": "Questo non è un file di impostazioni MyTV.",
            "Saved {0}.": "Salvato il {0}.",
            "Saved {0} from MyTV {1}.": "Salvato il {0} da MyTV {1}.",
            "Channel merges ({0} merged, {1} ignored)": "Unioni dei canali ({0} unite, {1} ignorate)",
            "Tick at least one.": "Scegli almeno una voce.",
            "Importing…": "Importo…",
            "Import failed": "Importazione non riuscita",
            "settings restored": "impostazioni ripristinate",
            "{0} new merges": "{0} unioni nuove",
            "{0} guide feeds": "{0} guide TV",
            "Done — {0}. The TV is regrouping channels.": "Fatto: {0}. La TV sta raggruppando i canali.",
            "Films and series": "Film e serie",
            "Add-ons": "Add-on",
            "Stremio add-ons for films and series. Paste the manifest address (…/manifest.json): the TV checks it before saving. A debrid key stays inside the add-on's own address, on the TV.": "Add-on Stremio per film e serie. Incolla l'indirizzo del manifest (…/manifest.json): la TV lo controlla prima di salvarlo. La chiave debrid resta dentro l'indirizzo dell'add-on, sulla TV.",
            "Add-on address": "Indirizzo dell'add-on",
            "Add add-on": "Aggiungi add-on",
            "None yet": "Nessuno per ora",
            "Remove add-on": "Rimuovi add-on",
            "Remove “{0}”? Its films and series streams leave the TV.": "Rimuovere “{0}”? I suoi flussi di film e serie spariscono dalla TV.",
            "Removed": "Rimosso",
            "Checking the add-on…": "Controllo l'add-on…",
            "Added": "Aggiunto",
            "Your own free TMDB key fills in posters, plots and cast the provider left blank. It stays on the TV and is never shown again.": "La tua chiave TMDB gratuita completa locandine, trame e cast che il fornitore lascia vuoti. Resta sulla TV e non viene più mostrata.",
            "TMDB API key": "Chiave API TMDB",
            "Remove key": "Rimuovi chiave",
            "Active": "Attiva",
            "No key": "Nessuna chiave",
            "Without a key MyTV stops filling in missing posters and plots.": "Senza chiave MyTV smette di completare locandine e trame mancanti.",
            "Parental": "Parental",
            "Groups to keep out of the guide, behind a PIN.": "Gruppi da tenere fuori dalla guida, dietro un PIN.",
            "Enter the TV's parental PIN.": "Inserisci il PIN parental della TV.",
            "Unlock": "Sblocca",
            "Wrong PIN.": "PIN sbagliato.",
            "Too many wrong PINs. Try again in {0} s.": "Troppi PIN sbagliati. Riprova tra {0} s.",
            "Remove PIN": "Rimuovi PIN",
            "Anyone can open Parental on the TV again": "Chiunque può riaprire Parental sulla TV",
            "Hidden groups": "Gruppi nascosti",
            "Hidden groups vanish from Live TV — list, All channels and search — until shown again.": "I gruppi nascosti spariscono dalla TV in diretta (lista, Tutti i canali e ricerca) finché non li rimostri.",
            "Show hidden groups": "Mostra i gruppi nascosti",
            "Until MyTV restarts on the TV": "Fino al prossimo riavvio di MyTV sulla TV",
            "Set — tap to change it": "Impostato: tocca per cambiarlo",
            "Not set — tap to set one": "Non impostato: tocca per crearne uno",
            "No channel groups yet.": "Ancora nessun gruppo di canali.",
            "Four digits.": "Quattro cifre.",
            "Next": "Avanti",
            "New PIN": "Nuovo PIN",
            "Type it again": "Ripetilo",
            "The PIN is four digits.": "Il PIN è di quattro cifre.",
            "The two PINs don't match.": "I due PIN non coincidono.",
            "PIN saved": "PIN salvato",
            "PIN removed": "PIN rimosso",
            "Anyone can open Parental on the TV again, and the hidden groups show until you set a new PIN.": "Chiunque potrà riaprire Parental sulla TV e i gruppi nascosti torneranno visibili finché non imposti un nuovo PIN.",
            "Sync, version, backup and restore.": "Sincronizzazione, versione, backup e ripristino.",
            "Sync": "Sincronizza",
            "Sync through the NAS": "Sincronizza tramite il NAS",
            "Every MyTV drops its “continue watching” into a folder on your NAS and reads the others'. No server, no account.": "Ogni MyTV lascia il suo “continua a guardare” in una cartella del NAS e legge quello degli altri. Niente server, niente account.",
            "Set up the NAS under Recordings first.": "Prima imposta il NAS in Registrazioni.",
            "Sync automatically": "Sincronizza da solo",
            "When MyTV starts and every few hours": "All'avvio di MyTV e ogni qualche ora",
            "Sync now": "Sincronizza ora",
            "Sharing straight from one TV to another stays on the TV (Settings › System › Sync).": "La condivisione diretta da una TV all'altra resta sulla TV (Impostazioni › Sistema › Sincronizza).",
            "Automatic": "Automatica",
            "By hand": "A mano",
            "Syncing…": "Sincronizzo…",
            "About": "Informazioni",
            "Check for updates": "Cerca aggiornamenti",
            "Release notes": "Novità delle versioni",
            "Checking…": "Controllo…",
            "Up to date": "Aggiornata",
            "MyTV {0} is out: install it from the TV (Settings › System › About).": "È uscita MyTV {0}: installala dalla TV (Impostazioni › Sistema › Informazioni).",
            "PIN": "PIN",
            "The language changes next time MyTV starts.": "La lingua cambia al prossimo avvio di MyTV."
          };
          var ITALIAN = (navigator.language || '').toLowerCase().indexOf('it') === 0;
          function t(s){
            var out = (ITALIAN && IT[s]) || s;
            for (var i = 1; i < arguments.length; i++) out = out.split('{' + (i - 1) + '}').join(String(arguments[i]));
            return out;
          }
          // Text written in the page itself: leaf text and placeholders, matched with runs of spaces
          // collapsed (the HTML wraps long lines).
          function translatePage(){
            if (!ITALIAN) return;
            document.documentElement.lang = 'it';
            var nodes = document.querySelectorAll('body *');
            for (var i = 0; i < nodes.length; i++) {
              var n = nodes[i];
              if (n.tagName === 'SCRIPT' || n.tagName === 'STYLE') continue;
              if (n.placeholder) n.placeholder = t(n.placeholder);
              for (var c = n.firstChild; c; c = c.nextSibling) {
                if (c.nodeType !== 3) continue;
                var key = c.nodeValue.replace(/\s+/g, ' ').trim();
                if (key && IT[key]) c.nodeValue = c.nodeValue.replace(/\S[\s\S]*\S|\S/, IT[key]);
              }
            }
          }
          translatePage();
          paintIcons();

          // ---- Sections and the bottom bar ----------------------------------------------------
          var scr = el('scr'), blob = el('blob');
          var tabs = Array.prototype.slice.call(document.querySelectorAll('.tab'));
          scr.classList.toggle('many', tabs.length > 5);
          function moveBlob(){
            var on = document.querySelector('.tab.on');
            blob.style.left = on.offsetLeft + 'px';
            blob.style.width = on.offsetWidth + 'px';
            scr.scrollLeft = on.offsetLeft - (scr.clientWidth - on.offsetWidth) / 2;
          }
          tabs.forEach(function(tab){
            tab.onclick = function(){
              tabs.forEach(function(x){ x.classList.toggle('on', x === tab); });
              document.querySelectorAll('.sect').forEach(function(s){ s.hidden = s.id !== 's-' + tab.getAttribute('data-s'); });
              window.scrollTo(0, 0);
              moveBlob();
            };
          });
          window.addEventListener('resize', moveBlob);
          window.addEventListener('load', moveBlob);
          moveBlob();

          // Switch rows: the whole row toggles. Returns the new state.
          function flip(sw){ sw.classList.toggle('on'); return sw.classList.contains('on'); }
          function pillChoice(box, value){
            box.querySelectorAll('.pill').forEach(function(p){ p.classList.toggle('on', p.getAttribute('data-v') === value); });
          }

          // ---- TV name ------------------------------------------------------------------------
          getJson('/info').then(function(r){
            if (!r.name) return;
            el('tvName').textContent = r.name;
            el('tvPill').hidden = false;
          }).catch(function(){});

          // ---- Groups ------------------------------------------------------------------------
          var data = { groups: [], off: [], merges: [], favourites: 0 };
          var FAV = 'fav';
          var currentGroup = null;    // the group being viewed: {key,label,…} or the favourites pseudo-group
          var rows = [];              // its channels, in display order

          function pill(text, kind, onclick, iconName){
            var b = document.createElement('button');
            b.className = 'pill sm' + (kind ? ' ' + kind : '');
            if (iconName) b.appendChild(iconEl(iconName));
            var s = document.createElement('span'); s.textContent = text; b.appendChild(s);
            b.onclick = function(e){ e.stopPropagation(); onclick(); };
            return b;
          }
          function ibtn(iconName, cls, onclick){
            var b = document.createElement('span');
            b.className = 'ibtn' + (cls ? ' ' + cls : '');
            b.appendChild(iconEl(iconName));
            b.onclick = function(e){ e.stopPropagation(); onclick(); };
            return b;
          }
          // The channel's logo, or its initials in the same box when it has none (like the TV's list).
          function initials(name){
            var words = (name || '').replace(/[^0-9A-Za-zÀ-ÿ ]+/g, ' ').trim().split(/\s+/);
            return ((words[0] || '').charAt(0) + (words[1] || '').charAt(0)).toUpperCase() || '?';
          }
          function logoEl(c){
            var box = document.createElement('div'); box.className = 'logo ini'; box.textContent = initials(c.name);
            if (!c.logo) return box;
            var img = document.createElement('img'); img.className = 'logo'; img.alt = ''; img.src = c.logo;
            img.onerror = function(){ img.replaceWith(box); };
            return img;
          }
          function textBlock(title, sub){
            var tx = document.createElement('div'); tx.className = 'tx';
            var a = document.createElement('div'); a.className = 't'; a.textContent = title; tx.appendChild(a);
            if (sub != null) { var b = document.createElement('div'); b.className = 'd'; b.textContent = sub; tx.appendChild(b); }
            return tx;
          }

          // ---- Drag to reorder ----------------------------------------------------------------
          // The dots handle: press and drag the row up or down; the page scrolls by itself near the
          // screen edges. Only rows marked .dragrow move; the list's other rows stay where they are.
          var drag = null;
          function handle(listEl, onDrop){
            var h = document.createElement('div');
            h.className = 'handle';
            h.appendChild(iconEl('r_dots-six-vertical'));
            h.onclick = function(e){ e.stopPropagation(); };
            h.addEventListener('pointerdown', function(e){
              e.preventDefault(); e.stopPropagation();
              var row = h.closest('.dragrow');
              var all = Array.prototype.slice.call(listEl.querySelectorAll('.dragrow'));
              drag = { list: listEl, row: row, from: all.indexOf(row), y: e.clientY, onDrop: onDrop, raf: 0 };
              row.classList.add('dragging');
              drag.raf = requestAnimationFrame(autoScroll);
            });
            return h;
          }
          // Moving the row in the page drops pointer capture, so the drag is followed on the document.
          document.addEventListener('pointermove', function(e){ if (drag) { drag.y = e.clientY; follow(); } });
          function endDrag(){
            if (!drag) return;
            var d = drag; drag = null;
            cancelAnimationFrame(d.raf);
            d.row.classList.remove('dragging');
            var to = Array.prototype.slice.call(d.list.querySelectorAll('.dragrow')).indexOf(d.row);
            if (to !== d.from && to >= 0) d.onDrop(d.from, to);
          }
          document.addEventListener('pointerup', endDrag);
          document.addEventListener('pointercancel', endDrag);
          // No page scroll under the finger while a row is held (the edges scroll on their own).
          document.addEventListener('touchmove', function(e){ if (drag) e.preventDefault(); }, { passive: false });

          // Put the dragged row where the finger is: before the first row whose middle is below it.
          function follow(){
            var rowsNow = Array.prototype.slice.call(drag.list.querySelectorAll('.dragrow'));
            var before = null;
            for (var i = 0; i < rowsNow.length; i++) {
              var r = rowsNow[i];
              if (r === drag.row) continue;
              var box = r.getBoundingClientRect();
              if (drag.y < box.top + box.height / 2) { before = r; break; }
            }
            if (before) { if (drag.row.nextSibling !== before) drag.list.insertBefore(drag.row, before); }
            else {
              var last = rowsNow[rowsNow.length - 1];
              if (last !== drag.row) last.after(drag.row);
            }
          }
          function autoScroll(){
            if (!drag) return;
            var top = 90, bottom = 150, step = 0;   // the bottom bar covers the lowest part of the screen
            if (drag.y < top) step = -Math.ceil((top - drag.y) / 6);
            else if (drag.y > window.innerHeight - bottom) step = Math.ceil((drag.y - (window.innerHeight - bottom)) / 6);
            if (step) { window.scrollBy(0, step); follow(); }
            drag.raf = requestAnimationFrame(autoScroll);
          }

          function loadGroups(){
            return getJson('/groups').then(function(d){
              data = d;
              renderGroups();
              renderOff();
            }).catch(function(){
              el('catList').innerHTML = '';
              var e = el('catEmpty'); e.hidden = false; e.textContent = t(UNREACH);
            });
          }

          function renderGroups(){
            var q = el('catSearch').value.trim().toLowerCase();
            var list = el('catList');
            list.innerHTML = '';
            var empty = el('catEmpty');
            if (!data.groups.length && !data.favourites) {
              empty.hidden = false; empty.textContent = t('No channels yet — add a provider in Sources to get started.');
              return;
            }
            empty.hidden = true;
            if (data.favourites && !q) {
              list.appendChild(groupRow({ key: FAV, label: t('Favourites'), count: data.favourites }, false, true));
            }
            var shown = 0;
            data.groups.forEach(function(g){
              if (q && g.label.toLowerCase().indexOf(q) < 0 && g.raw.toLowerCase().indexOf(q) < 0) return;
              // Dragging only on the full list: a filtered one has gaps the new order couldn't place.
              list.appendChild(groupRow(g, !q, false));
              shown++;
            });
            if (!shown && q) { empty.hidden = false; empty.textContent = t('No groups match that.'); }
          }

          function groupRow(g, draggable, fav){
            var row = document.createElement('div');
            row.className = 'ch' + (draggable ? ' dragrow' : '');
            if (draggable) row.appendChild(handle(el('catList'), moveGroup));
            else if (fav) row.appendChild(iconEl('f_star', 'fav'));
            else { var pad = document.createElement('span'); pad.className = 'nohandle'; row.appendChild(pad); }
            row.appendChild(textBlock(g.label, t('{0} channels', g.count)));
            row.appendChild(iconEl('r_caret-right', 'chev'));
            row.onclick = function(){ openGroup(g); };
            return row;
          }
          el('catSearch').addEventListener('input', renderGroups);

          function moveGroup(from, to){
            if (to < 0 || to >= data.groups.length || from === to) return;
            var item = data.groups.splice(from, 1)[0];
            data.groups.splice(to, 0, item);
            renderGroups();
            post('/groups/order', { keys: data.groups.map(function(g){ return g.key; }) })
              .then(function(){ setStatus('Group order saved', 'ok'); })
              .catch(failed);
          }

          function renderOff(){
            el('offCard').hidden = !data.off.length;
            el('offHead').textContent = t('Switched-off groups ({0})', data.off.length);
            var q = el('offSearch').value.trim().toLowerCase();
            var list = el('offList'); list.innerHTML = '';
            data.off.forEach(function(g){
              if (q && g.label.toLowerCase().indexOf(q) < 0 && g.raw.toLowerCase().indexOf(q) < 0) return;
              var row = document.createElement('div'); row.className = 'ch';
              var pad = document.createElement('span'); pad.className = 'nohandle'; row.appendChild(pad);
              row.appendChild(textBlock(g.raw));
              row.appendChild(pill(t('Turn on'), 'go', function(){
                post('/group/switch', { key: g.key, on: true, memberKeys: g.memberKeys })
                  .then(function(){ setStatus('Turned on — the TV is reloading its channels, back in a minute.', 'ok'); setTimeout(loadGroups, 1500); })
                  .catch(failed);
              }));
              list.appendChild(row);
            });
          }
          el('offSearch').addEventListener('input', renderOff);

          // ---- One group's channels -----------------------------------------------------------
          function openGroup(g){
            currentGroup = g;
            el('catView').hidden = true;
            el('chanView').hidden = false;
            el('chanHead').textContent = g.label;
            el('chanHead').classList.toggle('long', g.label.length > 18);
            window.scrollTo(0, 0);
            renderGroupTools();
            return reloadRows();
          }

          function reloadRows(){
            el('chanList').innerHTML = '';
            var empty = el('chanEmpty'); empty.hidden = true;
            return getJson('/group?key=' + encodeURIComponent(currentGroup.key)).then(function(r){
              rows = r.rows || [];
              renderRows();
            }).catch(function(){ empty.hidden = false; empty.textContent = t(UNREACH); });
          }

          function backToGroups(){
            el('chanView').hidden = true;
            el('catView').hidden = false;
            rows = []; currentGroup = null;
            window.scrollTo(0, 0);
            loadGroups();
          }
          el('back').onclick = backToGroups;

          function renderGroupTools(){
            var box = el('groupTools'); box.innerHTML = '';
            var g = currentGroup;
            if (g.key === FAV) return;
            var pills = document.createElement('div'); pills.className = 'pills'; pills.style.marginTop = '6px';
            pills.appendChild(pill(t('Rename'), '', function(){
              ask(t('Rename group'), g.renamed ? t('Provider name: “{0}”. Leave it empty to go back to it.', g.raw) : t('The name the TV shows for this group.'),
                  t('Save'), false, { value: g.label, placeholder: g.raw })
                .then(function(name){
                  if (name === false) return;
                  post('/group/rename', { key: g.key, name: name })
                    .then(function(){
                      setStatus(name ? 'Renamed' : 'Name reset', 'ok');
                      g.label = name || g.raw; g.renamed = !!name;
                      el('chanHead').textContent = g.label;
                      renderGroupTools();
                    })
                    .catch(failed);
                });
            }, 'r_pencil-simple'));
            pills.appendChild(pill(t('Merge into…'), '', function(){ openGroupMerge(g); }, 'r_link-simple'));
            pills.appendChild(pill(t('Switch off'), 'danger', function(){
              ask(t('Switch group off'), t('Switch off “{0}”? Its channels leave the TV until you turn it back on (under Switched-off groups).', g.label), t('Switch off'), true)
                .then(function(yes){
                  if (!yes) return;
                  post('/group/switch', { key: g.key, on: false, memberKeys: g.memberKeys })
                    .then(function(){ setStatus('Group switched off', 'ok'); backToGroups(); })
                    .catch(failed);
                });
            }, 'r_power'));
            box.appendChild(pills);
            // Groups merged into this one, each separable again.
            (data.merges || []).forEach(function(m){
              if (g.memberKeys.indexOf(m.into) < 0) return;
              var line = document.createElement('div'); line.className = 'incl';
              line.appendChild(iconEl('r_link-simple', 'ic'));
              var s = document.createElement('span'); s.style.flex = '1'; s.textContent = t('Includes “{0}”', m.fromLabel);
              line.appendChild(s);
              line.appendChild(pill(t('Separate'), '', function(){
                post('/group/merge', { from: m.from })
                  .then(function(){ setStatus('Separated', 'ok'); backToGroups(); })
                  .catch(failed);
              }));
              box.appendChild(line);
            });
          }

          function renderRows(){
            var listEl = el('chanList');
            listEl.innerHTML = '';
            var empty = el('chanEmpty');
            if (!rows.length) { empty.hidden = false; empty.textContent = t('No channels in this group.'); return; }
            empty.hidden = true;
            rows.forEach(function(c){ listEl.appendChild(buildRow(c)); });
          }

          function patchRow(c, body, okMsg, after){
            body.ids = c.ids;
            post('/row', body)
              .then(function(){ if (after) after(); setStatus(okMsg, 'ok'); })
              .catch(failed);
          }

          function buildRow(c){
            var row = document.createElement('div');
            row.className = 'ch dragrow' + (c.hidden ? ' hid' : '');
            row.style.cursor = 'default';
            row.appendChild(handle(el('chanList'), moveRow));

            row.appendChild(logoEl(c));

            var mid = document.createElement('div'); mid.className = 'tx';
            var name = document.createElement('div'); name.className = 't'; name.textContent = c.name; name.style.cursor = 'text';
            name.onclick = function(e){ e.stopPropagation(); startRename(name, c); };
            // One line under the name: "Hidden" first if it is, then the qualities (they can be many).
            var sub = document.createElement('div'); sub.className = 'd one';
            if (c.hidden) { var h = document.createElement('span'); h.className = 'hidtag'; h.textContent = t('Hidden'); sub.appendChild(h); }
            var quals = (c.qualities || []).join(' · ');
            if (quals) sub.appendChild(document.createTextNode(quals));
            else if (!c.hidden && c.renamed) sub.textContent = c.original;
            mid.appendChild(name);
            if (sub.childNodes.length) mid.appendChild(sub);
            row.appendChild(mid);

            row.appendChild(ibtn(c.favourite ? 'f_star' : 'r_star', c.favourite ? 'on' : '', function(){
              var target = !c.favourite;
              patchRow(c, { favourite: target }, target ? 'Favourited' : 'Unfavourited', function(){
                c.favourite = target;
                if (currentGroup.key === FAV && !target) rows.splice(rows.indexOf(c), 1);
                renderRows();
              });
            }));
            row.appendChild(ibtn(c.hidden ? 'r_eye-slash' : 'r_eye', c.hidden ? '' : 'seen', function(){
              var target = !c.hidden;
              patchRow(c, { hidden: target }, target ? 'Hidden from the TV' : 'Showing on the TV', function(){ c.hidden = target; renderRows(); });
            }));
            if (currentGroup.key !== FAV) row.appendChild(ibtn('r_dots-three', '', function(){ openMerge(c); }));
            return row;
          }

          function startRename(node, c){
            var input = document.createElement('input');
            input.type = 'text'; input.className = 'rename'; input.value = c.name;
            input.onclick = function(e){ e.stopPropagation(); };
            node.replaceWith(input); input.focus(); input.select();
            var closed = false;
            function finish(save){
              if (closed) return; closed = true;
              var val = input.value.trim();
              if (save && val !== c.name) {
                patchRow(c, { name: val }, 'Renamed', function(){ c.name = val || c.original; c.renamed = !!val; renderRows(); });
              } else renderRows();
            }
            input.addEventListener('keydown', function(e){
              if (e.key === 'Enter') { e.preventDefault(); finish(true); }
              else if (e.key === 'Escape') { finish(false); }
            });
            input.addEventListener('blur', function(){ finish(true); });
          }

          function moveRow(from, to){
            if (to < 0 || to >= rows.length || from === to) return;
            var item = rows.splice(from, 1)[0];
            rows.splice(to, 0, item);
            renderRows();
            post('/group/order', { group: currentGroup.key, keys: rows.map(function(c){ return c.key; }) })
              .then(function(){ setStatus('Order saved', 'ok'); })
              .catch(failed);
          }

          // ---- The bottom sheet: merge a channel, or a group, into another ----------------------
          var sheetMode = null;      // {kind:'channel', from} or {kind:'group', from}
          var searchTimer = null;
          function openSheet(title, withSearch){
            el('sheetTitle').textContent = title;
            el('sheetSearch').value = '';
            el('sheetSearchBox').hidden = !withSearch;
            el('sheet').hidden = false;
          }
          function closeSheet(){ el('sheet').hidden = true; sheetMode = null; }
          el('sheetClose').onclick = closeSheet;
          el('sheet').onclick = function(e){ if (e.target === el('sheet')) closeSheet(); };

          function openMerge(c){
            sheetMode = { kind: 'channel', from: c };
            openSheet(t('Merge “{0}” with…', c.name), true);
            renderMergeTargets(rows);
          }
          el('sheetSearch').addEventListener('input', function(){
            if (!sheetMode) return;
            var q = el('sheetSearch').value.trim();
            if (sheetMode.kind === 'group') { renderGroupTargets(q); return; }
            if (searchTimer) clearTimeout(searchTimer);
            if (q.length < 2) { renderMergeTargets(rows); return; }
            searchTimer = setTimeout(function(){
              getJson('/search?q=' + encodeURIComponent(q))
                .then(function(r){ renderMergeTargets(r.rows || []); })
                .catch(failed);
            }, 250);
          });
          function renderMergeTargets(list){
            var box = el('sheetList'); box.innerHTML = '';
            var from = sheetMode && sheetMode.from;
            list.forEach(function(x){
              if (!from || x.key === from.key || x.key.charAt(0) === '#') return;
              var row = document.createElement('div'); row.className = 'ch';
              var pad = document.createElement('span'); pad.className = 'nohandle'; row.appendChild(pad);
              row.appendChild(logoEl(x));
              row.appendChild(textBlock(x.name, (x.qualities || []).join(' · ') || null));
              row.onclick = function(){ mergeChannels(from, x); };
              box.appendChild(row);
            });
            if (!box.childNodes.length) {
              var d = document.createElement('div'); d.className = 'empty'; d.textContent = t('Type at least 2 letters to search every channel.');
              box.appendChild(d);
            }
          }
          function mergeChannels(from, into){
            if (from.key.charAt(0) === '#') { setStatus("This channel can't be merged.", 'err'); return; }
            ask(t('Merge channels'), t('Merge “{0}” into “{1}”? They become one channel called “{1}”.', from.name, into.name), t('Merge'))
              .then(function(yes){
                if (!yes) return;
                closeSheet();
                setStatus('Merging… (takes a few seconds)');
                post('/merge', { from: from.key, into: into.key, fromName: from.name, intoName: into.name })
                  .then(function(){ setStatus('Merged', 'ok'); if (currentGroup) reloadRows(); })
                  .catch(failed);
              });
          }

          function openGroupMerge(g){
            sheetMode = { kind: 'group', from: g };
            openSheet(t('Merge “{0}” into…', g.label), true);
            renderGroupTargets('');
          }
          function renderGroupTargets(q){
            var box = el('sheetList'); box.innerHTML = '';
            var g = sheetMode.from;
            q = q.toLowerCase();
            data.groups.forEach(function(o){
              if (o.key === g.key) return;
              if (q && o.label.toLowerCase().indexOf(q) < 0) return;
              var row = document.createElement('div'); row.className = 'ch';
              var pad = document.createElement('span'); pad.className = 'nohandle'; row.appendChild(pad);
              row.appendChild(textBlock(o.label, t('{0} channels', o.count)));
              row.onclick = function(){
                ask(t('Merge groups'), t('Merge “{0}” into “{1}”? Its channels show under “{1}”.', g.label, o.label), t('Merge'))
                  .then(function(yes){
                    if (!yes) return;
                    closeSheet();
                    post('/group/merge', { from: g.key, into: o.key })
                      .then(function(){ setStatus(t('Merged into {0}', o.label), 'ok'); backToGroups(); })
                      .catch(failed);
                  });
              };
              box.appendChild(row);
            });
          }

          // ---- Duplicate suggestions and merges made -----------------------------------------
          var dupsLoaded = false;
          el('dupCard').addEventListener('toggle', function(){ if (el('dupCard').open && !dupsLoaded) loadDuplicates(); });
          function loadDuplicates(){
            var list = el('dupList');
            list.innerHTML = '';
            var wait = document.createElement('div'); wait.className = 'empty'; wait.textContent = t('Looking for duplicates…');
            list.appendChild(wait);
            getJson('/duplicates').then(function(d){
              dupsLoaded = true;
              renderDuplicates(d);
            }).catch(function(){ list.innerHTML = ''; failed(); });
          }
          function pairLine(fromName, intoName){
            var what = document.createElement('div'); what.className = 'what';
            what.appendChild(document.createTextNode(fromName + '  →  '));
            var b = document.createElement('b'); b.textContent = intoName; what.appendChild(b);
            return what;
          }
          function renderDuplicates(d){
            var list = el('dupList'); list.innerHTML = '';
            if (!d.suggestions.length) {
              var none = document.createElement('div'); none.className = 'hint'; none.textContent = t('No likely duplicates right now.');
              list.appendChild(none);
            }
            d.suggestions.forEach(function(s){
              var line = document.createElement('div'); line.className = 'dup';
              line.appendChild(pairLine(s.fromName, s.intoName));
              line.appendChild(pill(t('Merge'), 'go', function(){
                setStatus('Merging… (takes a few seconds)');
                post('/merge', { from: s.from, into: s.into, fromName: s.fromName, intoName: s.intoName })
                  .then(function(){ setStatus('Merged', 'ok'); loadDuplicates(); })
                  .catch(failed);
              }));
              line.appendChild(pill(t('Ignore'), '', function(){
                post('/merge', { ignore: s.pairId })
                  .then(function(){ line.remove(); setStatus('Ignored', 'ok'); })
                  .catch(failed);
              }));
              list.appendChild(line);
            });
            var merged = el('mergedList'); merged.innerHTML = '';
            el('mergedHead').hidden = !d.merges.length;
            d.merges.forEach(function(m){
              var line = document.createElement('div'); line.className = 'dup';
              line.appendChild(pairLine(m.fromName, m.intoName));
              line.appendChild(pill(t('Separate'), '', function(){
                setStatus('Separating…');
                post('/merge', { from: m.from })
                  .then(function(){ setStatus('Separated', 'ok'); loadDuplicates(); })
                  .catch(failed);
              }));
              merged.appendChild(line);
            });
          }

          // ---- Recording / NAS settings ------------------------------------------------------
          function loadRecording(){
            getJson('/recording').then(function(r){
              el('recHost').value = r.host || '';
              el('recShare').value = r.share || '';
              el('recFolder').value = r.folder || '';
              el('recUser').value = r.user || '';
              el('recPass').placeholder = r.hasPassword ? t('•••• (unchanged)') : '';
              showRecSum(r.target === 'SMB', r.host, r.share);
            }).catch(function(){ /* leave the form blank if the TV can't be reached yet */ });
          }
          function showRecSum(inUse, host, share){
            el('recSum').textContent = host && share ? '\\\\' + host + '\\' + share + (inUse ? ' · ' + t('In use') : '') : t('Not set up');
          }
          function smbBody(){
            return {
              host: el('recHost').value.trim(),
              share: el('recShare').value.trim(),
              folder: el('recFolder').value.trim(),
              user: el('recUser').value.trim(),
              password: el('recPass').value
            };
          }
          function showTest(r){
            if (r && r.ok) setStatus('Connected to the NAS — recordings will save there.', 'ok');
            else setStatus(t("Couldn't reach the NAS: {0}", (r && r.error) || t('check the details')), 'err');
          }
          el('recSave').onclick = function(){
            var body = smbBody();
            if (!body.host || !body.share) { setStatus('Server and share are required.', 'err'); return; }
            setStatus('Saving & testing…');
            post('/recording', body)
              .then(function(){
                el('recPass').value = '';
                el('recPass').placeholder = t('•••• (unchanged)');
                showRecSum(true, body.host, body.share);
                return post('/recording/test', {});   // test the settings we just stored
              })
              .then(showTest)
              .catch(failed);
          };
          el('recTest').onclick = function(){
            setStatus('Testing…');
            post('/recording/test', smbBody()).then(showTest).catch(failed);
          };

          // ---- Logo pack -----------------------------------------------------------------------
          function showLogoPack(r){
            el('logoUrl').value = r.url || '';
            el('logoInfo').textContent = r.url ? t('{0} names in the pack', r.count) : '';
            if (r.source) pillChoice(el('logoSource'), r.source);
            el('logoGroups').classList.toggle('on', !!r.externalGroups);
            el('logoPackBox').hidden = (r.source === 'PROVIDER');
          }
          function saveLogoChoice(body){
            post('/logopack', body)
              .then(function(r){ showLogoPack(r); setStatus('Saved', 'ok'); })
              .catch(failed);
          }
          el('logoSource').querySelectorAll('.pill').forEach(function(p){
            p.onclick = function(){ saveLogoChoice({ source: p.getAttribute('data-v') }); };
          });
          el('logoGroupsRow').onclick = function(){ saveLogoChoice({ externalGroups: flip(el('logoGroups')) }); };
          el('logoSave').onclick = function(){
            setStatus('Loading…');
            post('/logopack', { url: el('logoUrl').value.trim() })
              .then(function(r){
                showLogoPack(r);
                if (r.error) setStatus(t('Could not load the pack: {0}', r.error), 'err');
                else setStatus('Saved', 'ok');
              })
              .catch(failed);
          };
          function loadLogoPack(){ getJson('/logopack').then(showLogoPack).catch(function(){}); }

          // ---- VPN ------------------------------------------------------------------------------
          function showVpn(r){
            el('vpnOn').classList.toggle('on', !!r.enabled);
            el('vpnBox').hidden = !r.enabled;
            el('vpnInfo').textContent = t(r.set ? 'Set — paste a new one to replace it' : 'Not set') + (r.state ? ' · ' + r.state : '');
            el('vpnSum').textContent = t(r.enabled ? 'On' : 'Off') + (r.enabled && r.state ? ' · ' + r.state : '');
          }
          function saveVpn(body){
            post('/vpn', body)
              .then(function(r){ el('vpnSecret').value = ''; showVpn(r); setStatus('Saved', 'ok'); })
              .catch(failed);
          }
          el('vpnOnRow').onclick = function(){ saveVpn({ enabled: flip(el('vpnOn')) }); };
          el('vpnSave').onclick = function(){
            var v = el('vpnSecret').value.trim();
            if (v) saveVpn({ secret: v });
          };
          function loadVpn(){ getJson('/vpn').then(showVpn).catch(function(){}); }

          // ---- Add a provider ----------------------------------------------------------------
          var provKind = 'xtream';
          function syncProvFields(){
            var k = provKind;
            pillChoice(el('provKind'), k);
            el('provUserField').hidden = (k !== 'xtream');
            el('provPassField').hidden = (k !== 'xtream');
            el('provMacField').hidden = (k !== 'stalker');
            el('provUrlLabel').textContent = t((k === 'm3u') ? 'Playlist URL' : (k === 'stalker' ? 'Portal URL' : 'Server address'));
            el('provUrl').placeholder = (k === 'm3u') ? 'http://example.com/playlist.m3u'
              : (k === 'stalker' ? 'http://portal.example.com:80/c' : 'http://example.com:8080');
          }
          el('provKind').querySelectorAll('.pill').forEach(function(p){
            p.onclick = function(){ provKind = p.getAttribute('data-v'); syncProvFields(); };
          });
          syncProvFields();

          function provBody(){
            return { id: editId, kind: provKind, name: el('provName').value.trim(), url: el('provUrl').value.trim(),
                     username: el('provUser').value.trim(), password: el('provPass').value, mac: el('provMac').value.trim() };
          }
          function provInvalid(b){
            if (!b.url) return 'Enter the URL.';
            if (b.kind === 'xtream' && (!b.username || (!b.password && !b.id))) return 'Username and password are required.';
            if (b.kind === 'stalker' && !b.mac) return 'A MAC address is required.';
            return null;
          }
          el('provTest').onclick = function(){
            var b = provBody(); var bad = provInvalid(b); if (bad){ setStatus(bad, 'err'); return; }
            setStatus('Testing…');
            post('/source/test', b)
              .then(function(r){ if (r && r.ok) setStatus(r.message || 'Looks good.', 'ok'); else setStatus((r && r.error) || 'Test failed', 'err'); })
              .catch(failed);
          };
          el('provSave').onclick = function(){
            var b = provBody(); var bad = provInvalid(b); if (bad){ setStatus(bad, 'err'); return; }
            setStatus('Adding & loading channels…');
            post('/source', b)
              .then(function(r){
                if (r && r.ok){
                  setStatus(t('Added — {0} channels loaded.', r.channels || 0), 'ok');
                  el('provUrl').value = ''; el('provUser').value = ''; el('provPass').value = '';
                  el('provMac').value = ''; el('provName').value = '';
                  endEdit(); el('provCard').open = false;
                  loadGroups(); loadSources();
                } else setStatus((r && r.error) || 'Could not add the provider', 'err');
              })
              .catch(failed);
          };

          // ---- Backup & restore -------------------------------------------------------------
          var bakText = null;
          el('bakDownload').onclick = function(){ location.href = withToken('/backup'); };
          el('bakMergesRow').onclick = function(){ flip(el('bakMerges')); };
          el('bakSettingsRow').onclick = function(){ if (!el('bakSettingsRow').dataset.off) flip(el('bakSettings')); };
          el('bakFile').addEventListener('change', function(){
            var f = el('bakFile').files[0];
            el('bakChoice').hidden = true; bakText = null;
            if (!f) return;
            f.text().then(function(text){
              var d = null;
              try { d = JSON.parse(text); } catch (e) {}
              if (!d || d.format !== 'opentv-settings') { setStatus("This isn't a MyTV settings file.", 'err'); return; }
              bakText = text;
              var n = (d.merges || []).length, ig = (d.ignoredPairs || []).length;
              var when = d.exportedAt ? new Date(d.exportedAt).toLocaleString() : '';
              el('bakInfo').textContent = d.app ? t('Saved {0} from MyTV {1}.', when, d.app) : t('Saved {0}.', when);
              el('bakMergesLabel').textContent = t('Channel merges ({0} merged, {1} ignored)', n, ig);
              el('bakMerges').classList.add('on');
              el('bakSettings').classList.toggle('on', !!d.settings);
              if (d.settings) delete el('bakSettingsRow').dataset.off; else el('bakSettingsRow').dataset.off = '1';
              el('bakSettingsRow').style.opacity = d.settings ? '' : '.45';
              el('bakChoice').hidden = false;
            });
          });
          el('bakRestore').onclick = function(){
            if (!bakText) return;
            var m = el('bakMerges').classList.contains('on'), st = el('bakSettings').classList.contains('on');
            if (!m && !st) { setStatus('Tick at least one.', 'err'); return; }
            setStatus('Importing…');
            fetch(withToken('/restore?merges=' + (m ? 1 : 0) + '&settings=' + (st ? 1 : 0)), {
              method: 'POST', headers: { 'Content-Type': 'application/json' }, body: bakText
            })
              .then(check, gone)
              .then(function(r){
                if (!r || !r.ok) { setStatus((r && r.error) || 'Import failed', 'err'); return; }
                var parts = [];
                if (r.settings) parts.push(t('settings restored'));
                if (m) parts.push(t('{0} new merges', r.merges));
                if (r.guides) parts.push(t('{0} guide feeds', r.guides));
                var msg = t('Done — {0}. The TV is regrouping channels.', parts.join(', '));
                if (r.languageChanged) msg += ' ' + t('The language changes next time MyTV starts.');
                setStatus(msg, 'ok');
                el('bakChoice').hidden = true; el('bakFile').value = ''; bakText = null;
              })
              .catch(failed);
          };

          // ---- Appearance and Playback: rows the TV describes --------------------------------
          // Each row comes with its title and note in the TV's language; the page only draws it and
          // sends back what was touched. The TV answers with the section again (rows can come and go).
          var prefsLoaded = {};
          function loadPrefs(section){
            getJson('/prefs?s=' + section).then(function(r){ prefsLoaded[section] = true; renderPrefs(section, r.rows); })
              .catch(function(){ el('prefs-' + section).innerHTML = ''; failed(); });
          }
          function sendPref(section, id, action, index, text){
            return post('/prefs', { section: section, id: id, action: action, index: index == null ? -1 : index, text: text })
              .then(function(r){
                renderPrefs(section, r.rows);
                setStatus(r.message === 'language' ? 'The language changes next time MyTV starts.' : 'Saved', 'ok');
              })
              .catch(failed);
          }
          function rowHead(row, extra){
            var hd = document.createElement('div'); hd.className = 'hd';
            hd.appendChild(textBlock(row.title, row.note || null));
            if (extra) hd.appendChild(extra);
            return hd;
          }
          function renderPrefs(section, list){
            var box = el('prefs-' + section); box.innerHTML = '';
            list.forEach(function(row){
              var d = document.createElement('div');
              if (row.type === 'group') { d.className = 'grp'; d.textContent = row.title; box.appendChild(d); return; }
              d.className = 'prow';
              if (row.type === 'pills' || row.type === 'multi') {
                d.appendChild(rowHead(row));
                var pills = document.createElement('div'); pills.className = 'pills';
                row.options.forEach(function(label, i){
                  var b = document.createElement('button');
                  b.className = 'pill' + (row.on.indexOf(i) >= 0 ? ' on' : '');
                  b.textContent = label;
                  b.onclick = function(){ sendPref(section, row.id, 'pick', i); };
                  pills.appendChild(b);
                });
                d.appendChild(pills);
              } else if (row.type === 'switch') {
                var sw = document.createElement('i'); sw.className = 'sw' + (row.checked ? ' on' : '');
                d.appendChild(rowHead(row, sw));
                d.classList.add('click');
                d.onclick = function(){ sw.classList.toggle('on'); sendPref(section, row.id, 'toggle'); };
              } else if (row.type === 'step') {
                var st = document.createElement('div'); st.className = 'stepper';
                var down = document.createElement('span'); down.className = 'sbtn' + (row.canDown ? '' : ' off'); down.appendChild(iconEl('r_minus'));
                var v = document.createElement('span'); v.className = 'v'; v.textContent = row.value;
                var up = document.createElement('span'); up.className = 'sbtn' + (row.canUp ? '' : ' off'); up.appendChild(iconEl('r_plus'));
                down.onclick = function(){ sendPref(section, row.id, 'down'); };
                up.onclick = function(){ sendPref(section, row.id, 'up'); };
                st.appendChild(down); st.appendChild(v); st.appendChild(up);
                d.appendChild(rowHead(row, st));
              } else if (row.type === 'action') {
                d.className = 'row';
                d.appendChild(iconEl('r_arrow-counter-clockwise', 'ic'));
                d.appendChild(textBlock(row.title, row.note || null));
                d.onclick = function(){ sendPref(section, row.id, 'run'); };
              } else if (row.type === 'select') {
                var val = document.createElement('span'); val.className = 'val';
                var vt = document.createElement('span'); vt.textContent = row.value; val.appendChild(vt);
                val.appendChild(iconEl('r_caret-right'));
                d.appendChild(rowHead(row, val));
                d.classList.add('click');
                d.onclick = function(){ openSelect(section, row); };
              } else if (row.type === 'text') {
                d.appendChild(rowHead(row));
                var line = document.createElement('div'); line.className = 'textrow';
                var inp = document.createElement('input'); inp.type = 'url'; inp.value = row.value || '';
                inp.setAttribute('autocapitalize', 'off'); inp.setAttribute('autocorrect', 'off'); inp.spellcheck = false;
                line.appendChild(inp);
                line.appendChild(pill(t('Save'), 'go', function(){ sendPref(section, row.id, 'set', -1, inp.value.trim()); }));
                d.appendChild(line);
              }
              box.appendChild(d);
            });
          }
          // A select row (language, team): its choices in the bottom sheet.
          function openSelect(section, row){
            sheetMode = { kind: 'select' };
            openSheet(row.title, false);
            var box = el('sheetList'); box.innerHTML = '';
            var wait = document.createElement('div'); wait.className = 'empty'; wait.textContent = t('Loading…'); box.appendChild(wait);
            getJson('/prefs/options?id=' + encodeURIComponent(row.id)).then(function(r){
              box.innerHTML = '';
              r.options.forEach(function(label, i){
                var line = document.createElement('div'); line.className = 'ch';
                var pad = document.createElement('span'); pad.className = 'nohandle'; line.appendChild(pad);
                line.appendChild(textBlock(label));
                if (label === row.value) line.appendChild(iconEl('r_check', 'chev'));
                line.onclick = function(){ closeSheet(); sendPref(section, row.id, 'pick', i); };
                box.appendChild(line);
              });
            }).catch(failed);
          }

          // ---- Providers ---------------------------------------------------------------------
          var editId = 0;
          function loadSources(){ getJson('/sources').then(renderSources).catch(function(){}); }
          function sourceAct(body, okMsg){
            return post('/sources', body).then(function(r){ renderSources(r); if (okMsg) setStatus(okMsg, 'ok'); }).catch(failed);
          }
          function renderSources(r){
            var box = el('provList'); box.innerHTML = '';
            if (!r.sources.length) { var e = document.createElement('p'); e.className = 'hint'; e.textContent = t('No providers yet.'); box.appendChild(e); }
            r.sources.forEach(function(src){
              var card = document.createElement('div'); card.className = 'prov' + (src.enabled ? '' : ' off');
              var hd = document.createElement('div'); hd.className = 'hd';
              hd.appendChild(iconEl('r_hard-drives'));
              hd.appendChild(textBlock(src.name, (src.enabled ? src.kind : t('Disabled')) + ' · ' + src.host));
              card.appendChild(hd);
              var pills = document.createElement('div'); pills.className = 'pills'; pills.style.marginBottom = '0';
              pills.appendChild(pill(t('Edit'), '', function(){ startEdit(src); }, 'r_pencil-simple'));
              pills.appendChild(pill(t(src.enabled ? 'Disable' : 'Switch on'), src.enabled ? '' : 'go', function(){
                sourceAct({ id: src.id, action: src.enabled ? 'disable' : 'enable' }, 'Saved');
              }));
              pills.appendChild(pill(t('Remove'), 'danger', function(){
                ask(t('Remove provider'), t('Remove “{0}”? Its channels, films and series leave the TV.', src.name), t('Remove'), true)
                  .then(function(yes){ if (yes) sourceAct({ id: src.id, action: 'remove' }, 'Saved').then(loadGroups); });
              }, 'r_trash'));
              card.appendChild(pills);
              if (src.format && src.enabled) {
                var lab = document.createElement('div'); lab.className = 'sublabel'; lab.textContent = t('Stream format'); card.appendChild(lab);
                var f = document.createElement('div'); f.className = 'pills fmt';
                [['HLS', 'HLS'], ['MPEG_TS', 'MPEG-TS']].forEach(function(o){
                  var b = document.createElement('button'); b.className = 'pill sm' + (src.format === o[0] ? ' on' : ''); b.textContent = o[1];
                  b.onclick = function(){ sourceAct({ id: src.id, action: 'format', value: o[0] }, 'Saved'); };
                  f.appendChild(b);
                });
                card.appendChild(f);
              }
              box.appendChild(card);
            });
            var c = el('contentPills').querySelectorAll('.pill');
            [r.live, r.movies, r.series].forEach(function(on, i){ c[i].classList.toggle('on', !!on); });
          }
          el('contentPills').querySelectorAll('.pill').forEach(function(b){
            b.onclick = function(){ sourceAct({ action: 'content', index: +b.getAttribute('data-i2') }, 'Saved'); };
          });
          el('refreshAll').onclick = function(){ sourceAct({ action: 'refresh' }, 'Refreshing the catalogue…'); };

          // Edit = the add form, filled in; a blank password keeps the TV's.
          function startEdit(src){
            getJson('/source?id=' + src.id).then(function(d){
              editId = d.id;
              provKind = d.kind; syncProvFields();
              el('provName').value = d.name || '';
              el('provUrl').value = d.url || '';
              el('provUser').value = d.username || '';
              el('provPass').value = '';
              el('provPass').placeholder = d.hasPassword ? t('•••• (unchanged)') : '';
              el('provMac').value = d.mac || '';
              el('provCardTitle').textContent = t('Edit provider');
              el('provSaveLabel').textContent = t('Save & reload channels');
              el('provCancel').hidden = false;
              el('provCard').open = true;
              el('provCard').scrollIntoView({ behavior: 'smooth', block: 'start' });
            }).catch(failed);
          }
          function endEdit(){
            editId = 0;
            ['provName', 'provUrl', 'provUser', 'provPass', 'provMac'].forEach(function(id){ el(id).value = ''; });
            el('provPass').placeholder = '';
            el('provCardTitle').textContent = t('Add a provider');
            el('provSaveLabel').textContent = t('Add & load channels');
            el('provCancel').hidden = true;
          }
          el('provCancel').onclick = function(){ endEdit(); el('provCard').open = false; };

          // ---- Guide feeds -------------------------------------------------------------------
          var guideLoaded = false;
          el('guideCard').addEventListener('toggle', function(){ if (el('guideCard').open && !guideLoaded) loadGuide(); });
          function loadGuide(){ getJson('/guide').then(function(r){ guideLoaded = true; renderGuide(r); }).catch(failed); }
          function guideAct(body, okMsg){
            return post('/guide', body).then(function(r){ renderGuide(r); if (okMsg) setStatus(okMsg, 'ok'); }).catch(failed);
          }
          function renderGuide(r){
            var on = r.feeds.filter(function(f){ return f.enabled; }).length;
            el('guideSum').textContent = r.downloading ? t('Downloading the guides…') : t('{0} of {1} on', on, r.feeds.length);
            var box = el('feedList'); box.innerHTML = '';
            r.feeds.forEach(function(f){
              var row = document.createElement('div'); row.className = 'swrow feed';
              var origin = t(f.origin === 'builtin' ? 'Built in' : (f.origin === 'provider' ? 'From the provider' : 'Yours'));
              row.appendChild(textBlock(f.name, origin + (f.host ? ' · ' + f.host : '') + (f.lastResult ? ' · ' + f.lastResult : '')));
              if (f.origin === 'custom') {
                row.appendChild(ibtn('r_trash', '', function(){
                  ask(t('Remove guide'), t('Remove “{0}” and its programmes?', f.name), t('Remove'), true)
                    .then(function(yes){ if (yes) guideAct({ id: f.id, action: 'remove' }, 'Saved'); });
                }));
              }
              var sw = document.createElement('i'); sw.className = 'sw' + (f.enabled ? ' on' : '');
              row.appendChild(sw);
              row.onclick = function(){ flip(sw); guideAct({ id: f.id, action: f.enabled ? 'off' : 'on' }, 'Saved'); };
              box.appendChild(row);
            });
          }
          el('feedAdd').onclick = function(){
            var url = el('feedUrl').value.trim();
            if (!url) { setStatus('Enter the URL.', 'err'); return; }
            guideAct({ action: 'add', name: el('feedName').value.trim(), url: url }, 'Downloading the guides…')
              .then(function(){ el('feedUrl').value = ''; el('feedName').value = ''; });
          };
          el('feedRefresh').onclick = function(){ guideAct({ action: 'refresh' }, 'Downloading the guides…'); };

          // ---- Categories (live, films, series) ----------------------------------------------
          var cats = null, catsKind = 'LIVE';
          var CATS_SHOWN = 150;
          el('catsCard').addEventListener('toggle', function(){ if (el('catsCard').open && !cats) loadCats(); });
          el('catsKind').querySelectorAll('.pill').forEach(function(b){
            b.onclick = function(){ catsKind = b.getAttribute('data-v'); pillChoice(el('catsKind'), catsKind); el('catsSearch').value = ''; loadCats(); };
          });
          function loadCats(){
            el('catsList').innerHTML = '';
            var w = document.createElement('div'); w.className = 'empty'; w.textContent = t('Loading…'); el('catsList').appendChild(w);
            getJson('/categories?kind=' + catsKind).then(function(r){ cats = r; renderCats(); }).catch(failed);
          }
          function renderCats(){
            var live = cats.kind === 'LIVE';
            el('catsRules').hidden = !live;
            el('itOnly').classList.toggle('on', !!cats.italianOnly);
            el('fSport').classList.toggle('on', !cats.foreignSportOff);
            var on = cats.items.filter(function(c){ return c.on; }).length;
            el('catsSum').textContent = t('{0} of {1} on', on, cats.items.length);
            var q = el('catsSearch').value.trim().toLowerCase();
            var box = el('catsList'); box.innerHTML = '';
            var list = cats.items.filter(function(c){ return !q || c.label.toLowerCase().indexOf(q) >= 0; });
            list.slice(0, CATS_SHOWN).forEach(function(c){
              var row = document.createElement('div'); row.className = 'swrow';
              row.appendChild(textBlock(c.label));
              var sw = document.createElement('i'); sw.className = 'sw' + (c.on ? ' on' : ''); row.appendChild(sw);
              row.onclick = function(){
                var target = !c.on; flip(sw);
                post('/categories', { kind: cats.kind, keys: [c.key], on: target })
                  .then(function(r){ cats = r; renderCats(); setStatus(target ? 'Switched on — it comes back with the next refresh, in a minute.' : 'Switched off', 'ok'); })
                  .catch(failed);
              };
              box.appendChild(row);
            });
            if (list.length > CATS_SHOWN) {
              var more = document.createElement('p'); more.className = 'hint'; more.textContent = t('{0} more — use the search', list.length - CATS_SHOWN);
              box.appendChild(more);
            }
          }
          el('catsSearch').addEventListener('input', function(){ if (cats) renderCats(); });
          function langRule(body){
            body.kind = 'LIVE';
            post('/categories', body).then(function(r){ cats = r; renderCats(); setStatus('Saved', 'ok'); loadGroups(); }).catch(failed);
          }
          el('itOnlyRow').onclick = function(){ langRule({ italianOnly: flip(el('itOnly')) }); };
          el('fSportRow').onclick = function(){ langRule({ foreignSportOff: !flip(el('fSport')) }); };


          // ---- Add-ons -------------------------------------------------------------------------
          // The TV sends each add-on's name and host only: the full address can hold a debrid key.
          function showAddons(r){
            var box = el('addonList'); box.innerHTML = '';
            el('addonSum').textContent = r.addons.length ? r.addons.map(function(a){ return a.name; }).join(', ') : t('None yet');
            r.addons.forEach(function(a, i){
              var row = document.createElement('div'); row.className = 'swrow'; row.style.background = 'var(--subs)';
              row.appendChild(textBlock(a.name, a.host));
              row.appendChild(pill(t('Remove'), 'danger', function(){
                ask(t('Remove add-on'), t('Remove “{0}”? Its films and series streams leave the TV.', a.name), t('Remove'), true).then(function(ok){
                  if (ok) post('/addons', { action: 'remove', index: i }).then(function(x){ showAddons(x); setStatus('Removed', 'ok'); }).catch(failed);
                });
              }));
              box.appendChild(row);
            });
          }
          el('addonAdd').onclick = function(){
            var url = el('addonUrl').value.trim();
            if (!url) return;
            setStatus('Checking the add-on…', 'ok');
            post('/addons', { action: 'add', url: url }).then(function(r){
              showAddons(r);
              if (r.error) setStatus(r.error, 'err');
              else { el('addonUrl').value = ''; setStatus('Added', 'ok'); }
            }).catch(failed);
          };
          function loadAddons(){ getJson('/addons').then(showAddons).catch(function(){}); }

          // ---- TMDB ----------------------------------------------------------------------------
          function showTmdb(r){
            el('tmdbSum').textContent = t(r.set ? 'Active' : 'No key');
            el('tmdbClear').hidden = !r.set;
            el('tmdbKey').placeholder = r.set ? t('Set — paste a new one to replace it') : '';
          }
          el('tmdbSave').onclick = function(){
            var k = el('tmdbKey').value.trim();
            if (!k) return;
            post('/tmdb', { key: k }).then(function(r){ el('tmdbKey').value = ''; showTmdb(r); setStatus('Saved', 'ok'); }).catch(failed);
          };
          el('tmdbClear').onclick = function(){
            ask(t('Remove key'), t('Without a key MyTV stops filling in missing posters and plots.'), t('Remove'), true).then(function(ok){
              if (ok) post('/tmdb', { key: '' }).then(function(r){ showTmdb(r); setStatus('Removed', 'ok'); }).catch(failed);
            });
          };
          function loadTmdb(){ getJson('/tmdb').then(showTmdb).catch(function(){}); }

          // ---- Parental ------------------------------------------------------------------------
          // Every request carries the PIN; the TV checks it each time and locks after a few wrong
          // tries. The page keeps it only in memory, for as long as it is open.
          var parPin = '', par = null;
          function parSend(body){
            body.pin = parPin;
            return post('/parental', body).then(showParental);
          }
          function showParental(r){
            par = r;
            el('parLock').hidden = r.open;
            el('parBody').hidden = !r.open;
            if (!r.open) {
              el('parLockText').textContent = r.waitSeconds > 0 ? t('Too many wrong PINs. Try again in {0} s.', r.waitSeconds)
                : t(parPin ? 'Wrong PIN.' : "Enter the TV's parental PIN.");
              parPin = '';
              return r;
            }
            el('parPinSum').textContent = t(r.pinSet ? 'Set — tap to change it' : 'Not set — tap to set one');
            el('parPinClear').hidden = !r.pinSet;
            el('parShow').classList.toggle('on', !!r.showHidden);
            renderParental();
            return r;
          }
          function renderParental(){
            var q = el('parSearch').value.trim().toLowerCase();
            var box = el('parList'); box.innerHTML = '';
            var list = par.groups.filter(function(g){ return !q || g.label.toLowerCase().indexOf(q) >= 0; });
            if (!par.groups.length) { var e = document.createElement('div'); e.className = 'empty'; e.textContent = t('No channel groups yet.'); box.appendChild(e); }
            list.slice(0, CATS_SHOWN).forEach(function(g){
              var row = document.createElement('div'); row.className = 'swrow';
              row.appendChild(textBlock(g.label, g.hidden ? t('Hidden') : null));
              var sw = document.createElement('i'); sw.className = 'sw' + (g.hidden ? ' on' : ''); row.appendChild(sw);
              row.onclick = function(){
                var on = flip(sw);
                parSend({ action: 'hide', key: g.key, on: on }).then(function(){ setStatus(on ? 'Hidden from the TV' : 'Showing on the TV', 'ok'); }).catch(failed);
              };
              box.appendChild(row);
            });
            if (list.length > CATS_SHOWN) {
              var more = document.createElement('p'); more.className = 'hint'; more.textContent = t('{0} more — use the search', list.length - CATS_SHOWN);
              box.appendChild(more);
            }
          }
          el('parSearch').addEventListener('input', function(){ if (par && par.open) renderParental(); });
          function parUnlock(){
            parPin = el('parPin').value.trim();
            el('parPin').value = '';
            parSend({ action: 'open' }).catch(failed);
          }
          el('parOpen').onclick = parUnlock;
          el('parPin').addEventListener('keydown', function(e){ if (e.key === 'Enter') parUnlock(); });
          el('parShowRow').onclick = function(){
            var on = flip(el('parShow'));
            parSend({ action: 'showHidden', on: on }).then(function(){ setStatus('Saved', 'ok'); }).catch(failed);
          };
          // The new PIN typed twice, hidden, in the yes/no window.
          function askPin(title){
            var f = el('askInput');
            f.type = 'password'; f.setAttribute('inputmode', 'numeric'); f.maxLength = 4;
            return ask(title, t('Four digits.'), t('Next'), false, { value: '', placeholder: '••••' }).then(function(v){
              f.type = 'text'; f.removeAttribute('inputmode'); f.removeAttribute('maxLength');
              return v;
            });
          }
          el('parPinRow').onclick = function(){
            askPin(t('New PIN')).then(function(a){
              if (a === false) return;
              if (!/^\d{4}$/.test(a)) { setStatus('The PIN is four digits.', 'err'); return; }
              askPin(t('Type it again')).then(function(b){
                if (b === false) return;
                if (a !== b) { setStatus("The two PINs don't match.", 'err'); return; }
                parSend({ action: 'setPin', newPin: a }).then(function(){ parPin = a; setStatus('PIN saved', 'ok'); }).catch(failed);
              });
            });
          };
          el('parPinClear').onclick = function(){
            ask(t('Remove PIN'), t('Anyone can open Parental on the TV again, and the hidden groups show until you set a new PIN.'), t('Remove'), true).then(function(ok){
              if (ok) parSend({ action: 'clearPin' }).then(function(){ parPin = ''; setStatus('PIN removed', 'ok'); }).catch(failed);
            });
          };
          function loadParental(){ parSend({ action: 'open' }).catch(failed); }

          // ---- Sync ----------------------------------------------------------------------------
          function showSync(r){
            el('syncNeeds').hidden = r.nas;
            el('syncBox').hidden = !r.nas;
            el('syncAuto').classList.toggle('on', !!r.auto);
            el('syncSum').textContent = !r.nas ? t('Not set up') : t(r.auto ? 'Automatic' : 'By hand');
            if (r.message) { el('syncMsg').textContent = r.message; setStatus(r.message, r.ok ? 'ok' : 'err'); }
          }
          el('syncAutoRow').onclick = function(){
            post('/sync', { action: 'auto', on: flip(el('syncAuto')) }).then(function(r){ showSync(r); setStatus('Saved', 'ok'); }).catch(failed);
          };
          el('syncNow').onclick = function(){
            el('syncMsg').textContent = t('Syncing…');
            post('/sync', { action: 'nas' }).then(showSync).catch(failed);
          };
          function loadSync(){ getJson('/sync').then(showSync).catch(function(){}); }

          // ---- About ---------------------------------------------------------------------------
          var checkingUpdate = false;
          el('aboutRow').onclick = function(){
            if (checkingUpdate) return;
            checkingUpdate = true;
            el('aboutSum').textContent = t('Checking…');
            post('/update/check', {}).then(function(r){
              el('aboutSum').textContent = r.newer ? t('MyTV {0} is out: install it from the TV (Settings › System › About).', r.newer) : t('Up to date');
            }).catch(failed).then(function(){ checkingUpdate = false; });
          };

          // Sections that load when first opened.
          tabs.forEach(function(tab){
            tab.addEventListener('click', function(){
              var s = tab.getAttribute('data-s');
              if ((s === 'appearance' || s === 'playback') && !prefsLoaded[s]) loadPrefs(s);
              if (s === 'parental' && !(par && par.open)) loadParental();
              if (s === 'system') loadSync();
            });
          });

          loadGroups();
          loadSources();
          loadRecording();
          loadLogoPack();
          loadVpn();
          loadAddons();
          loadTmdb();
          getJson('/info').then(function(r){ el('aboutVer').textContent = 'MyTV ' + r.version; }).catch(function(){});
        </script>
        </body>
        </html>
    """.trimIndent()
}
