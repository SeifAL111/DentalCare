import { Resource } from '@angular/core';

/** Reads a resource without throwing while it is loading or in error. */
export function valeurOu<T>(resource: Resource<T | undefined>, defaut: T): T {
  return resource.hasValue() ? (resource.value() as T) : defaut;
}
