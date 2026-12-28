import { MatButtonModule } from '@angular/material/button';
import { MatDialogModule } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { ReactiveFormsModule } from '@angular/forms';

/** Modules et styles communs aux petits formulaires ouverts dans une fenêtre. */
export const FORM_DIALOG_IMPORTS = [ReactiveFormsModule, MatDialogModule, MatFormFieldModule, MatInputModule, MatButtonModule];

export const FORM_DIALOG_STYLES = `
  mat-dialog-content { display: flex; flex-direction: column; gap: 0.75rem; }
  mat-dialog-content > :first-child { margin-top: 0.5rem; }
  p { margin: 0; color: var(--mat-sys-on-surface); }
`;
