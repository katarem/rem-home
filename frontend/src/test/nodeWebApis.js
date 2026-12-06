// Vitest's jsdom environment sends jsdom Blob/File/FormData through Node's fetch with a bridge that loses
// the file bytes and name with this jsdom version, so uploads would never reach MSW intact. Tests use
// Node's own implementations instead (Vitest's Request is a subclass of Node's Request).
// Plain JavaScript on purpose: it needs Node modules, and the app sources are type-checked without Node types.
import { Blob, File } from 'node:buffer';

const NodeRequest = Object.getPrototypeOf(globalThis.Request);
if (typeof NodeRequest !== 'function' || NodeRequest.name !== 'Request') {
  throw new Error('Unexpected Request global: cannot restore the Node.js implementation');
}
const NodeFormData = (await new Response(new URLSearchParams()).formData()).constructor;

Object.assign(globalThis, { Blob, File, FormData: NodeFormData, Request: NodeRequest });
