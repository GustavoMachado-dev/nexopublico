import { createHash } from "node:crypto";
import { execFileSync } from "node:child_process";
import { readFile, lstat } from "node:fs/promises";
import path from "node:path";
import process from "node:process";
import console from "node:console";
import * as prettier from "prettier";

// Existing formatting debt may only shrink. Changing a file requires formatting
// it; editing this manifest must never make new or modified debt acceptable.
const manifestPath = ".format-baseline.json";
const bootstrapManifestSha256 = "5f2de7426674fec5e896a802e028ea60e86660553da43611cc59253caf66d23b";
// Preserve existing asset/generated-file exclusions, without allowing a PR to
// bypass the gate by adding wildcard ignores. Policy changes need a separate,
// explicit review of this checker as well as .prettierignore.
const ignorePolicy = "build/\n.react-router/\nnode_modules/\npublic/\npackage-lock.json\n";
const root = process.cwd();

function git(...args) {
  return execFileSync("git", args, { cwd: root, encoding: "utf8", stdio: ["ignore", "pipe", "pipe"] });
}

function parseManifest(text) {
  const manifest = JSON.parse(text);
  if (manifest.schemaVersion !== 1 || !manifest.files || typeof manifest.files !== "object" || Array.isArray(manifest.files)) {
    throw new Error("Invalid formatting-debt manifest.");
  }
  for (const [file, hash] of Object.entries(manifest.files)) {
    if (path.posix.isAbsolute(file) || file.includes("\\") || file.split("/").includes("..") || !/^[a-f0-9]{64}$/.test(hash)) {
      throw new Error(`Invalid formatting-debt entry: ${file}`);
    }
  }
  return manifest.files;
}

async function main() {
  if ((await readFile(path.join(root, ".prettierignore"), "utf8")) !== ignorePolicy) {
    throw new Error("Prettier ignore policy changed; review gate configuration separately.");
  }
  const manifestBytes = await readFile(path.join(root, manifestPath));
  const baseline = parseManifest(manifestBytes.toString("utf8"));
  const baseRef = process.env.FORMAT_BASE_REF || "HEAD";
  if (baseRef !== "HEAD" && !/^[a-f0-9]{40,64}$/.test(baseRef)) throw new Error("FORMAT_BASE_REF must be a commit SHA.");
  const firstPush = /^0+$/.test(baseRef);
  if (!firstPush) git("cat-file", "-e", `${baseRef}^{commit}`);

  let previous;
  if (!firstPush) {
    let previousText;
    try {
      previousText = git("show", `${baseRef}:${manifestPath}`);
    } catch (error) {
      // An absent file is expected only when introducing this gate.
      let exists = true;
      try {
        git("cat-file", "-e", `${baseRef}:${manifestPath}`);
      } catch {
        exists = false;
      }
      if (exists) throw error;
    }
    if (previousText !== undefined) previous = parseManifest(previousText);
  }

  if (previous === undefined) {
    const digest = createHash("sha256").update(manifestBytes).digest("hex");
    if (digest !== bootstrapManifestSha256) throw new Error("Initial formatting baseline differs from the reviewed bootstrap snapshot.");
  } else {
    for (const [file, hash] of Object.entries(baseline)) {
      if (previous[file] !== hash) throw new Error(`Formatting debt cannot be added or changed: ${file}`);
    }
  }

  const files = [...new Set(git("ls-files", "--cached", "--others", "--exclude-standard", "-z").split("\0").filter(Boolean))].sort();
  const failures = [];
  const existingDebt = [];
  let checked = 0;
  for (const file of files) {
    const filename = path.join(root, file);
    let stat;
    try {
      stat = await lstat(filename);
    } catch (error) {
      if (error.code === "ENOENT") continue;
      throw error;
    }
    if (!stat.isFile() || stat.isSymbolicLink()) continue;
    const info = await prettier.getFileInfo(filename, { ignorePath: path.join(root, ".prettierignore"), withNodeModules: false });
    if (info.ignored || !info.inferredParser) continue;
    checked++;
    const bytes = await readFile(filename);
    const config = (await prettier.resolveConfig(filename)) || {};
    if (await prettier.check(bytes.toString("utf8"), { ...config, filepath: filename })) continue;
    const digest = createHash("sha256").update(bytes).digest("hex");
    if (baseline[file] === digest) existingDebt.push(file);
    else failures.push(file);
  }

  console.log(`Formatting checked ${checked} files; unchanged baseline debt: ${existingDebt.length}; violations: ${failures.length}.`);
  for (const file of failures) console.error(`Format required (new or modified file): ${file}`);
  if (failures.length) process.exitCode = 1;
}

main().catch((error) => {
  console.error(`Formatting gate failed: ${error.message}`);
  process.exitCode = 1;
});
