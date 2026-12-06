// Generates src/api/schema.gen.ts from the backend OpenAPI contract.
// Same output as the openapi-typescript CLI, except that `format: binary` properties become `Blob`
// instead of `string`, so multipart uploads (`file`) can be typed with the File the user picked.
import { writeFile } from 'node:fs/promises';

import openapiTS, { astToString, COMMENT_HEADER } from 'openapi-typescript';
import ts from 'typescript';

const contract = new URL('../../openapi/rem-home.json', import.meta.url);
const output = new URL('../src/api/schema.gen.ts', import.meta.url);

const BLOB = ts.factory.createTypeReferenceNode(ts.factory.createIdentifier('Blob'));
const NULL = ts.factory.createLiteralTypeNode(ts.factory.createNull());

const ast = await openapiTS(contract, {
  transform(schemaObject) {
    if (schemaObject.format !== 'binary') {
      return undefined;
    }
    return schemaObject.nullable ? ts.factory.createUnionTypeNode([BLOB, NULL]) : BLOB;
  },
});

await writeFile(output, COMMENT_HEADER + astToString(ast));
