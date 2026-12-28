import { DatePipe } from '@angular/common';
import {
  Component,
  TemplateRef,
  computed,
  effect,
  inject,
  input,
  numberAttribute,
  signal,
  untracked,
  viewChild,
} from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { Router } from '@angular/router';
import { DossierApi } from '../../core/services/dossier-api';
import { Patients } from '../../core/services/patients';
import { Session } from '../../core/services/session';
import { Avatar } from '../../shared/components/avatar';
import { Icon } from '../../shared/components/icon';
import { LoadState } from '../../shared/components/load-state';
import { PageHeading } from '../../shared/components/page-heading';
import { Panel } from '../../shared/components/panel';
import { StatusBadge } from '../../shared/components/status-badge';
import {
  CategorieAllergie,
  Severite,
  TypeAntecedent,
  VerificationMedicament,
} from '../../shared/models/dossier';
import { Notifier } from '../../shared/notifier';
import { LibellePipe } from '../../shared/pipes/libelle-pipe';
import { PersonnePipe } from '../../shared/pipes/personne-pipe';
import { versIdentifiant } from '../../shared/rules';

type Onglet = 'apercu' | 'consentements' | 'acces';

const FACTEURS = [
  { code: 'ANTICOAGULANT', libelle: 'Traitement anticoagulant' },
  { code: 'BISPHOSPHONATES', libelle: 'Traitement par bisphosphonates' },
  { code: 'RADIOTHERAPIE_CERVICO_FACIALE', libelle: 'Radiothérapie cervico-faciale' },
  { code: 'CARDIOPATHIE_A_RISQUE', libelle: 'Cardiopathie à risque' },
  { code: 'IMMUNODEPRESSION', libelle: 'Immunodépression' },
  { code: 'DIABETE_DESEQUILIBRE', libelle: 'Diabète déséquilibré' },
  { code: 'TABAC', libelle: 'Tabagisme' },
  { code: 'GROSSESSE', libelle: 'Grossesse' },
];

@Component({
  selector: 'app-patients-page',
  imports: [
    DatePipe,
    ReactiveFormsModule,
    MatDialogModule,
    Avatar,
    Icon,
    LoadState,
    PageHeading,
    Panel,
    StatusBadge,
    LibellePipe,
    PersonnePipe,
  ],
  templateUrl: './patients-page.html',
})
export class PatientsPage {
  private readonly api = inject(DossierApi);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  private readonly router = inject(Router);
  private readonly patients = inject(Patients);
  private readonly fb = inject(FormBuilder).nonNullable;
  protected readonly session = inject(Session);

  /** `?dossier=3` opens that record, which is how the top bar search links here. */
  readonly dossier = input(undefined, { transform: numberAttribute });

  protected readonly groupes = ['A+', 'A-', 'B+', 'B-', 'AB+', 'AB-', 'O+', 'O-'];
  protected readonly categories: CategorieAllergie[] = [
    'MEDICAMENT',
    'MATERIAU',
    'ALIMENT',
    'AUTRE',
  ];
  protected readonly severites: Severite[] = ['LEGERE', 'MODEREE', 'SEVERE', 'ANAPHYLAXIE'];
  protected readonly typesAntecedent: TypeAntecedent[] = [
    'MEDICAL',
    'CHIRURGICAL',
    'FAMILIAL',
    'TRAITEMENT_EN_COURS',
    'HABITUDE_DE_VIE',
  ];
  protected readonly facteurs = FACTEURS;
  protected readonly onglets: { code: Onglet; libelle: string }[] = [
    { code: 'apercu', libelle: 'Aperçu' },
    { code: 'consentements', libelle: 'Consentements' },
    { code: 'acces', libelle: 'Journal d’accès' },
  ];

  protected readonly recherche = signal('');
  protected readonly page = signal(0);
  protected readonly dossiers = rxResource({
    params: () => ({
      recherche: versIdentifiant(this.recherche()),
      page: this.page(),
    }),
    stream: ({ params }) => this.api.lister(params.recherche, params.page, 10),
  });

  protected readonly choisiId = signal<number | null>(null);
  protected readonly onglet = signal<Onglet>('apercu');
  protected readonly detail = rxResource({
    params: () => this.choisiId() ?? undefined,
    stream: ({ params }) => this.api.consulter(params),
  });
  protected readonly risques = rxResource({
    params: () => this.choisiId() ?? undefined,
    stream: ({ params }) => this.api.facteursRisque(params),
  });
  protected readonly acces = rxResource({
    params: () => (this.onglet() === 'acces' ? (this.choisiId() ?? undefined) : undefined),
    stream: ({ params }) => this.api.journalAcces(params),
  });
  protected readonly verification = signal<VerificationMedicament | null>(null);
  protected readonly conclusion = computed(() => {
    const resultat = this.verification();
    return resultat?.raisons.length ? resultat.niveau : null;
  });

  protected readonly creationForm = this.fb.group({
    nom: ['', [Validators.required, Validators.pattern(/^[\p{L}][\p{L} '-]*$/u)]],
    groupeSanguin: [''],
    observations: [''],
  });
  protected readonly allergieForm = this.fb.group({
    substance: ['', Validators.required],
    categorie: ['MEDICAMENT' as CategorieAllergie],
    severite: ['MODEREE' as Severite],
    reaction: [''],
  });
  protected readonly antecedentForm = this.fb.group({
    type: ['MEDICAL' as TypeAntecedent],
    description: ['', Validators.required],
    facteurRisque: [''],
  });
  protected readonly medicamentForm = this.fb.group({ medicament: ['', Validators.required] });

  private readonly fiche = viewChild.required<TemplateRef<unknown>>('fiche');

  constructor() {
    effect(() => {
      const id = this.dossier();
      if (id) {
        untracked(() => this.ouvrir(id));
      }
    });
  }

  protected chercher(texte: string) {
    this.recherche.set(texte);
    this.page.set(0);
  }

  protected ouvrir(id: number) {
    this.choisiId.set(id);
    this.onglet.set('apercu');
    this.verification.set(null);
    this.medicamentForm.reset();
    this.dialog.closeAll();
    this.dialog
      .open(this.fiche(), { width: '680px', maxWidth: '95vw' })
      .afterClosed()
      .subscribe(() => {
        if (this.dossier() === id) {
          void this.router.navigate(['/dossiers']);
        }
      });
  }

  protected ouvrirCreation(template: TemplateRef<unknown>) {
    this.creationForm.reset();
    this.dialog.open(template, { width: '480px', maxWidth: '95vw' });
  }

  protected creer() {
    const { nom, groupeSanguin, observations } = this.creationForm.getRawValue();
    this.notifier.executer(
      this.api.creer({
        patientId: `patient-${versIdentifiant(nom)}`,
        groupeSanguin: groupeSanguin || null,
        observations: observations || null,
      }),
      'Dossier créé.',
      () => {
        this.dialog.closeAll();
        this.dossiers.reload();
        this.patients.source.reload();
      },
    );
  }

  protected ajouterAllergie(id: number) {
    const { reaction, ...allergie } = this.allergieForm.getRawValue();
    this.notifier.executer(
      this.api.ajouterAllergie(id, { ...allergie, reaction: reaction || null }),
      'Allergie ajoutée.',
      () => {
        this.allergieForm.reset();
        this.recharger();
      },
    );
  }

  protected declarerAucuneAllergie(id: number) {
    this.notifier.executer(
      this.api.declarerAucuneAllergie(id),
      'Absence d’allergie enregistrée.',
      () => this.recharger(),
    );
  }

  protected ajouterAntecedent(id: number) {
    const { facteurRisque, ...antecedent } = this.antecedentForm.getRawValue();
    this.notifier.executer(
      this.api.ajouterAntecedent(id, { ...antecedent, facteurRisque: facteurRisque || null }),
      'Antécédent ajouté.',
      () => {
        this.antecedentForm.reset();
        this.recharger();
      },
    );
  }

  protected verifier(id: number) {
    const { medicament } = this.medicamentForm.getRawValue();
    this.verification.set(null);
    this.notifier.executer(
      this.api.verifierMedicament(id, medicament),
      'Vérification terminée.',
      (resultat) => this.verification.set(resultat),
    );
  }

  private recharger() {
    this.detail.reload();
    this.risques.reload();
    this.dossiers.reload();
  }
}
