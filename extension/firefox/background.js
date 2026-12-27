/* Interactive_UI_for_Gemini — Firefox MV3 Background Script */
const extApi = typeof browser !== 'undefined' ? browser : chrome;

extApi.runtime.onInstalled.addListener(() => {
  try {
    extApi.contextMenus.create({
      id: 'iufg_import_selection',
      title: 'Import selection as HTML/SVG Canvas',
      contexts: ['selection']
    });
  } catch (e) {}

  IUFG.loadAllState().catch(() => {});
});

extApi.contextMenus.onClicked.addListener(async (info) => {
  if (info.menuItemId !== 'iufg_import_selection' || !info.selectionText) return;
  const found = IUFG.extractCanvasesFromText(info.selectionText);
  if (found.length === 0) return;
  const data = await IUFG.storageGet([IUFG.STORAGE_KEYS.CANVASES]);
  const list = Array.isArray(data[IUFG.STORAGE_KEYS.CANVASES]) ? data[IUFG.STORAGE_KEYS.CANVASES] : [];
  const byKey = new Map(list.map((c) => [c.key, c]));
  found.forEach((f) => byKey.set(f.key, f));
  const merged = Array.from(byKey.values()).sort(
    (a, b) => (b.pinned ? 1 : 0) - (a.pinned ? 1 : 0) || (b.createdAt || 0) - (a.createdAt || 0)
  );
  await IUFG.storageSet({ [IUFG.STORAGE_KEYS.CANVASES]: merged });
  extApi.tabs.create({
    url: extApi.runtime.getURL('viewer.html?key=' + encodeURIComponent(found[0].key))
  });
});
