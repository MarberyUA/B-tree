// Types for btree.js, the ES module TeaVM generates from com.practice.web.BTreeWeb.
// Every function returns a JSON string (see OperationResult in types.ts).

export function reset(t: number): string;
export function insert(key: number): string;
export function remove(key: number): string;
export function search(key: number): string;
export function insertAll(keys: Int32Array): string;
export function state(): string;
