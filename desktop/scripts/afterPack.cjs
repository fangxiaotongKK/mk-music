const path = require('path');
const fs = require('fs');
const { rcedit } = require('rcedit');

exports.default = async function afterPack(context) {
  if (context.electronPlatformName !== 'win32') return;
  const exeName = `${context.packager.appInfo.productFilename}.exe`;
  const exePath = path.join(context.appOutDir, exeName);
  const icoPath = path.join(context.packager.projectDir, 'assets', 'icon.ico');
  const version = context.packager.appInfo.version;

  if (!fs.existsSync(exePath) || !fs.existsSync(icoPath)) {
    console.warn('[afterPack] Skipping rcedit: missing exe or ico', { exePath, icoPath });
    return;
  }

  console.log(`[afterPack] Embedding MK音乐 icon & metadata into ${exeName} (v${version})...`);
  await rcedit(exePath, {
    icon: icoPath,
    'file-version': version,
    'product-version': version,
    'version-string': {
      ProductName: 'MK音乐',
      FileDescription: 'MK音乐桌面版',
      CompanyName: 'MK',
      InternalName: 'MK音乐',
      OriginalFilename: exeName
    }
  });
  console.log('[afterPack] rcedit completed successfully.');
};
