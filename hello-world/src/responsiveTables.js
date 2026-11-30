/**
 * Phone screens show each table row as a card (see styles.css). Every card line needs its column
 * heading, so this copies the text of each <th> into the matching cells' data-label attribute.
 *
 * It runs for every table on every page, including rows React adds later, so components do not
 * have to repeat the column names on every <td>. Cells spanning several columns get no label.
 */
export function startResponsiveTables(root) {
  let scheduled = false;

  const label = () => {
    scheduled = false;
    root.querySelectorAll('table').forEach(table => {
      const heads = [...table.querySelectorAll('thead th')].map(th => th.textContent.trim());
      if (!heads.length) return;
      table.querySelectorAll('tbody tr').forEach(tr => {
        let col = 0;
        for (const cell of tr.children) {
          const span = cell.colSpan || 1;
          const text = span === 1 ? heads[col] ?? '' : '';
          if (cell.dataset.label !== text) cell.dataset.label = text;
          col += span;
        }
      });
    });
  };

  // Batch the work: many DOM changes in one render are labelled once, on the next frame.
  // Only child-list changes are watched, so setting data-label cannot trigger itself.
  new MutationObserver(() => {
    if (!scheduled) {
      scheduled = true;
      requestAnimationFrame(label);
    }
  }).observe(root, { childList: true, subtree: true });
}
