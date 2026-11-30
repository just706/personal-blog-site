const { chromium, expect } = require('@playwright/test');
const { execFileSync } = require('node:child_process');
if (process.env.BLOG_OUTAGE_TEST !== '1') {
  throw new Error('Set BLOG_OUTAGE_TEST=1 only when the dedicated just706-outage-test database is running on port 55433.');
}
(async () => {
  const browser = await chromium.launch({ executablePath: 'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe', headless: true });
  try {
    const page = await browser.newPage();
    await page.goto('http://127.0.0.1:3002/admin');
    await page.getByLabel('本地开发密码').fill('local-test-password-123');
    await page.getByRole('button', { name: '登录' }).click();
    await page.getByRole('button', { name: '新建文章' }).waitFor();
    for (const [id, value] of Object.entries({slug:'outage-check',title:'公开旧版',excerpt:'摘要',category:'测试',body:'原始正文'})) await page.locator('#'+id).fill(value);
    await page.getByRole('button', { name: '保存草稿' }).click();
    await page.getByText('草稿已保存。').waitFor();
    await page.getByRole('button', { name: '发布更新' }).click();
    await page.getByText('文章已发布。').waitFor();
    await page.locator('#title').fill('断线期间的修改');
    execFileSync('docker', ['stop','just706-outage-test']);
    await page.getByRole('button', { name: '保存草稿' }).click();
    await expect(page.locator('.save-feedback')).toContainText('操作失败', { timeout: 20000 });
    await expect(page.locator('#title')).toHaveValue('断线期间的修改');
    const failed = await page.request.get('http://127.0.0.1:8081/api/articles/outage-check', {timeout:20000});
    if (failed.status() !== 503) throw Error('Unexpected outage status: ' + failed.status());
    execFileSync('docker', ['start','just706-outage-test']);
    await expect.poll(async () => (await page.request.get('http://127.0.0.1:8081/api/articles/outage-check', {timeout:15000})).status(), {timeout:30000}).toBe(200);
    const old = await (await page.request.get('http://127.0.0.1:8081/api/articles/outage-check')).json();
    if (old.title !== '公开旧版') throw Error('Published snapshot changed during outage');
    await page.getByRole('button', { name: '保存草稿' }).click();
    await page.getByText('草稿已保存。').waitFor();
    const stillOld = await (await page.request.get('http://127.0.0.1:8081/api/articles/outage-check')).json();
    if (stillOld.title !== '公开旧版') throw Error('Saving draft changed public snapshot');
    await page.getByRole('button', { name: '发布更新' }).click();
    await page.getByText('文章已发布。').waitFor();
    const updated = await (await page.request.get('http://127.0.0.1:8081/api/articles/outage-check')).json();
    if (updated.title !== '断线期间的修改') throw Error('Publication not updated');
    console.log('Outage, input preservation, recovery, and publication passed');
  } finally { try { execFileSync('docker',['start','just706-outage-test']); } catch {} await browser.close(); }
})().catch(e => { console.error(e); process.exit(1); });
