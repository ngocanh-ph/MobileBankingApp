// Xuất seed-data.json bằng test SeedDataExporter của app (cần JDK, đã có khi build app).
import { spawnSync } from 'node:child_process';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..', '..');
const gradlew = join(root, process.platform === 'win32' ? 'gradlew.bat' : 'gradlew');
const result = spawnSync(process.platform === 'win32' ? `"${gradlew}"` : gradlew,
  ['cleanTestDebugUnitTest', 'testDebugUnitTest', '--tests', '*SeedDataExporter*', '--console=plain', '-q'],
  { cwd: root, stdio: 'inherit', shell: process.platform === 'win32', env: { ...process.env, SEED_EXPORT: '1' } });
if (result.status !== 0) {
  console.error('Xuất dữ liệu mẫu thất bại.');
  process.exit(result.status ?? 1);
}
