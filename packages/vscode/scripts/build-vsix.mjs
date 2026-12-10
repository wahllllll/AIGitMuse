import fs from "node:fs";
import path from "node:path";
import zlib from "node:zlib";

const pkgDir = process.cwd();
const pkg = JSON.parse(fs.readFileSync(path.join(pkgDir, "package.json"), "utf8"));
const outName = `${pkg.name}-${pkg.version}-vscode.vsix`;
const outPath = path.join(pkgDir, outName);

const REPO_RAW_BASE = "https://raw.githubusercontent.com/wahllllll/AIGitMuse/main";
const REPO_BLOB_BASE = "https://github.com/wahllllll/AIGitMuse/blob/main";

function xmlEsc(s) {
  return String(s ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&apos;");
}

function rewriteReadmeForMarketplace(md) {
  return md
    .replace(/src="\.\/docs\/assets\//g, `src="${REPO_RAW_BASE}/docs/assets/`)
    .replace(/\(\.\/docs\/assets\//g, `(${REPO_RAW_BASE}/docs/assets/`)
    .replace(/href="\.\//g, `href="${REPO_BLOB_BASE}/`)
    .replace(/\(\.\//g, `(${REPO_BLOB_BASE}/`);
}

const crcTable = new Uint32Array(256);
for (let i = 0; i < 256; i++) {
  let c = i;
  for (let k = 0; k < 8; k++) c = (c & 1) ? (0xedb88320 ^ (c >>> 1)) : (c >>> 1);
  crcTable[i] = c >>> 0;
}
function crc32(buf) {
  let c = 0xffffffff;
  for (let i = 0; i < buf.length; i++) c = crcTable[(c ^ buf[i]) & 0xff] ^ (c >>> 8);
  return (c ^ 0xffffffff) >>> 0;
}
function buildZip(files) {
  const locals = [], centrals = [];
  let offset = 0;
  for (const f of files) {
    const nameBuf = Buffer.from(f.name, "utf8");
    const crc = crc32(f.data);
    const comp = f.data.length ? zlib.deflateRawSync(f.data) : f.data;
    const method = f.data.length ? 8 : 0;
    const lh = Buffer.alloc(30);
    lh.writeUInt32LE(0x04034b50, 0); lh.writeUInt16LE(20, 4); lh.writeUInt16LE(0x0800, 6); lh.writeUInt16LE(method, 8);
    lh.writeUInt32LE(crc, 14); lh.writeUInt32LE(comp.length, 18); lh.writeUInt32LE(f.data.length, 22); lh.writeUInt16LE(nameBuf.length, 26);
    locals.push(lh, nameBuf, comp);
    const ch = Buffer.alloc(46);
    ch.writeUInt32LE(0x02014b50, 0); ch.writeUInt16LE(20, 4); ch.writeUInt16LE(20, 6); ch.writeUInt16LE(0x0800, 8); ch.writeUInt16LE(method, 10);
    ch.writeUInt32LE(crc, 16); ch.writeUInt32LE(comp.length, 20); ch.writeUInt32LE(f.data.length, 24); ch.writeUInt16LE(nameBuf.length, 28);
    ch.writeUInt32LE(0x20, 38); ch.writeUInt32LE(offset, 42);
    centrals.push(ch, nameBuf);
    offset += lh.length + nameBuf.length + comp.length;
  }
  const cBuf = Buffer.concat(centrals);
  const eocd = Buffer.alloc(22);
  eocd.writeUInt32LE(0x06054b50, 0); eocd.writeUInt16LE(files.length, 8); eocd.writeUInt16LE(files.length, 10);
  eocd.writeUInt32LE(cBuf.length, 12); eocd.writeUInt32LE(offset, 16);
  return Buffer.concat([...locals, cBuf, eocd]);
}

// OPC standard: Default Extension attributes MUST NOT have a leading dot
const contentTypes = `<?xml version="1.0" encoding="utf-8"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="json" ContentType="application/json"/>
  <Default Extension="js" ContentType="application/javascript"/>
  <Default Extension="png" ContentType="image/png"/>
  <Default Extension="svg" ContentType="image/svg+xml"/>
  <Default Extension="md" ContentType="text/markdown"/>
  <Default Extension="txt" ContentType="text/plain"/>
  <Default Extension="vsixmanifest" ContentType="text/xml"/>
</Types>`;

const repoUrl = typeof pkg.repository === "string" ? pkg.repository : (pkg.repository?.url || "https://github.com/wahllllll/AIGitMuse");
const bugsUrl = pkg.bugs?.url || `${repoUrl}/issues`;
const homeUrl = pkg.homepage || `${repoUrl}#readme`;
const bannerColor = pkg.galleryBanner?.color || "#0F172A";
const bannerTheme = pkg.galleryBanner?.theme || "dark";

const manifest = `<?xml version="1.0" encoding="utf-8"?>
<PackageManifest Version="2.0.0" xmlns="http://schemas.microsoft.com/developer/vsx-schema/2011" xmlns:d="http://schemas.microsoft.com/developer/vsx-schema-design/2011">
  <Metadata>
    <Identity Language="en-US" Id="${xmlEsc(pkg.name)}" Version="${xmlEsc(pkg.version)}" Publisher="${xmlEsc(pkg.publisher)}"/>
    <DisplayName>${xmlEsc(pkg.displayName)}</DisplayName>
    <Description xml:space="preserve">${xmlEsc(pkg.description)}</Description>
    <Tags>${xmlEsc((pkg.keywords || []).join(","))}</Tags>
    <Categories>${xmlEsc((pkg.categories || []).join(","))}</Categories>
    <GalleryFlags>Public</GalleryFlags>
    <Properties>
      <Property Id="Microsoft.VisualStudio.Code.Engine" Value="${xmlEsc(pkg.engines.vscode)}"/>
      <Property Id="Microsoft.VisualStudio.Code.ExtensionDependencies" Value=""/>
      <Property Id="Microsoft.VisualStudio.Code.ExtensionPack" Value=""/>
      <Property Id="Microsoft.VisualStudio.Code.ExtensionKind" Value="workspace"/>
      <Property Id="Microsoft.VisualStudio.Services.Links.Source" Value="${xmlEsc(repoUrl)}"/>
      <Property Id="Microsoft.VisualStudio.Services.Links.Getstarted" Value="${xmlEsc(REPO_BLOB_BASE + "/docs/USER_GUIDE.md")}"/>
      <Property Id="Microsoft.VisualStudio.Services.Links.GitHub" Value="${xmlEsc(repoUrl)}"/>
      <Property Id="Microsoft.VisualStudio.Services.Links.Support" Value="${xmlEsc(bugsUrl)}"/>
      <Property Id="Microsoft.VisualStudio.Services.Links.Learn" Value="${xmlEsc(homeUrl)}"/>
      <Property Id="Microsoft.VisualStudio.Services.Branding.Color" Value="${xmlEsc(bannerColor)}"/>
      <Property Id="Microsoft.VisualStudio.Services.Branding.Theme" Value="${xmlEsc(bannerTheme)}"/>
      <Property Id="Microsoft.VisualStudio.Services.GitHubFlavoredMarkdown" Value="true"/>
      <Property Id="Microsoft.VisualStudio.Services.Content.Pricing" Value="Free"/>
    </Properties>
    <License>extension/LICENSE.txt</License>
    <Icon>extension/${xmlEsc(pkg.icon)}</Icon>
  </Metadata>
  <Installation>
    <InstallationTarget Id="Microsoft.VisualStudio.Code"/>
  </Installation>
  <Dependencies/>
  <Assets>
    <Asset Type="Microsoft.VisualStudio.Code.Manifest" Path="extension/package.json" Addressable="true"/>
    <Asset Type="Microsoft.VisualStudio.Services.Content.Details" Path="extension/README.md" Addressable="true"/>
    <Asset Type="Microsoft.VisualStudio.Services.Content.Changelog" Path="extension/CHANGELOG.md" Addressable="true"/>
    <Asset Type="Microsoft.VisualStudio.Services.Content.License" Path="extension/LICENSE.txt" Addressable="true"/>
    <Asset Type="Microsoft.VisualStudio.Services.Icons.Default" Path="extension/${xmlEsc(pkg.icon)}" Addressable="true"/>
  </Assets>
</PackageManifest>`;

const readmeRaw = fs.readFileSync(path.resolve(pkgDir, "../../README.md"), "utf8");
const readmeMarketplace = rewriteReadmeForMarketplace(readmeRaw);
const changelogRaw = fs.readFileSync(path.resolve(pkgDir, "../../CHANGELOG.md"), "utf8");
const licenseRaw = fs.readFileSync(path.resolve(pkgDir, "../../LICENSE"), "utf8");

const files = [
  { name: "[Content_Types].xml", data: Buffer.from(contentTypes, "utf8") },
  { name: "extension.vsixmanifest", data: Buffer.from(manifest, "utf8") },
  { name: "extension/package.json", data: fs.readFileSync(path.join(pkgDir, "package.json")) },
  { name: "extension/dist/extension.js", data: fs.readFileSync(path.join(pkgDir, "dist/extension.js")) },
  { name: "extension/media/icon.png", data: fs.readFileSync(path.join(pkgDir, "media/icon.png")) },
  { name: "extension/media/commit-light.svg", data: fs.readFileSync(path.join(pkgDir, "media/commit-light.svg")) },
  { name: "extension/media/commit-dark.svg", data: fs.readFileSync(path.join(pkgDir, "media/commit-dark.svg")) },
  { name: "extension/LICENSE.txt", data: Buffer.from(licenseRaw, "utf8") },
  { name: "extension/CHANGELOG.md", data: Buffer.from(changelogRaw, "utf8") },
  { name: "extension/README.md", data: Buffer.from(readmeMarketplace, "utf8") }
];

const zip = buildZip(files);
fs.writeFileSync(outPath, zip);
if (!fs.readFileSync(outPath).equals(zip)) throw new Error("VSIX readback mismatch");
const distDst = path.resolve(pkgDir, "../../dist", outName);
fs.writeFileSync(distDst, zip);
if (!fs.readFileSync(distDst).equals(zip)) throw new Error("dist VSIX readback mismatch");
console.log(`Built Marketplace-ready VSIX -> ${distDst} (${(zip.length / 1024).toFixed(1)} KB)`);
