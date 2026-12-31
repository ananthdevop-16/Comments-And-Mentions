let nextTemporaryId = -1;

export function generateTemporaryId(): number {

  return nextTemporaryId--;

}