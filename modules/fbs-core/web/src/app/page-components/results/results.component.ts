import {
  Component,
  Input,
  OnInit,
  OnDestroy,
  ChangeDetectionStrategy,
} from "@angular/core";
import { DomSanitizer, SafeResourceUrl } from "@angular/platform-browser";
import { Submission } from "../../model/Submission";
import { MatTableDataSource } from "@angular/material/table";
import { CheckResult } from "../../model/CheckResult";
import { SubmissionService } from "src/app/service/submission.service";
import { Clipboard } from "@angular/cdk/clipboard";
import { MatSnackBar } from "@angular/material/snack-bar";
import { TaskProviderService } from "src/app/service/task-provider.service";
import { TaskProvider } from "src/app/model/TaskProvider";
import { AuthService } from "src/app/service/auth.service";

@Component({
  selector: "app-results",
  templateUrl: "./results.component.html",
  styleUrls: ["./results.component.scss"],
  changeDetection: ChangeDetectionStrategy.Eager,
  standalone: false,
})
export class ResultsComponent implements OnInit, OnDestroy {
  constructor(
    private submissionService: SubmissionService,
    private clipboard: Clipboard,
    private snackbar: MatSnackBar,
    private taskProviderService: TaskProviderService,
    private sanitizer: DomSanitizer,
    private authService: AuthService
  ) {}

  columns = ["checkerType", "query", "resultText", "exitCode"];
  taskProviders: TaskProvider[] = [];
  activeResultProvider: TaskProvider | null = null;
  activeCheckResult: CheckResult | null = null;
  safeResultUiUrl: SafeResourceUrl | null = null;

  ngOnInit(): void {
    const { uid, cid, tid } = this.context;
    this.submissionService
      .getAllSubmissions(uid, cid, tid)
      .subscribe((AllSubmissions) => {
        this.allSubmissions = AllSubmissions;
      });

    window.addEventListener("message", this.handlePostMessage);

    this.taskProviderService.getAllActiveTaskProviders().subscribe(
      (providers) => {
        this.taskProviders = providers || [];
        if (this.displayedSubmission) {
          this.updateResultUi(this.displayedSubmission);
        }
      },
      (err) => console.error("Could not load task providers for results", err)
    );
  }

  ngOnDestroy(): void {
    window.removeEventListener("message", this.handlePostMessage);
  }

  dataSource = new MatTableDataSource<CheckResult>();

  allSubmissions: Submission[];
  displayedSubmission: Submission;

  resultDataSource: MatTableDataSource<any>[] = [];
  resultColumns = [];

  expectedDataSource: MatTableDataSource<any>[] = [];
  expectedColumns = [];

  tableViewAsGrid = false;

  index: number;

  @Input() set submissions(submissions: Submission[]) {
    const lengthHasChanged = this.allSubmissions != submissions;
    this.allSubmissions = submissions;
    if (lengthHasChanged) {
      this.selectLast();
      this.display(submissions[submissions.length - 1]);
    }
  }

  @Input() displayTables: boolean;

  @Input() context: { uid: number; cid: number; tid: number };

  @Input() isText: Boolean;

  submissionContent: string;

  subscription: any;

  submission: Submission;

  mathResult: Array<[string, string]> | null;

  handleSubmission(event): void {
    this.submission = this.allSubmissions.find(
      (item) => this.allSubmissions.indexOf(item) == event.index
    );
    if (this.submission.results.length > 1) {
      this.columns = ["checkerType", "query", "resultText", "exitCode"];
    } else {
      this.columns = ["query", "resultText", "exitCode"];
    }
    this.getSubmissionContent(this.submission);
    this.display(this.submission);
  }

  getSubmissionContent(submission: Submission) {
    if (this.context !== undefined) {
      const { uid, cid, tid } = this.context;
      this.submissionService
        .getTaskSubmissionsContent(uid, cid, tid, submission.id)
        .subscribe((text) => (this.submissionContent = text));
    }
  }

  display(submission: Submission) {
    if (submission === undefined) {
      return;
    }
    this.displayedSubmission = submission;
    this.dataSource.data = submission.results;

    this.resultDataSource = [];
    this.resultColumns = [];
    this.expectedDataSource = [];
    this.expectedColumns = [];
    this.mathResult = null;
    this.updateResultUi(submission);

    submission.results.forEach((res) => {
      const extInfo: any = res.extInfo;

      if (res.checkerType === "spreadsheet") {
        this.mathResult = Object.entries(extInfo);
      }

      if (extInfo && extInfo.type === "compareTable") {
        this.resultColumns.push(extInfo.result.head);
        const resultSource = new MatTableDataSource<any>();
        resultSource.data = extInfo.result.rows;
        this.resultDataSource.push(resultSource);

        this.expectedColumns.push(extInfo.expected.head);
        const expectedSource = new MatTableDataSource<any>();
        expectedSource.data = extInfo.expected.rows;
        this.expectedDataSource.push(expectedSource);
      }
    });
  }

  toggleTableView() {
    this.tableViewAsGrid = !this.tableViewAsGrid;
  }

  selectLast() {
    setTimeout(() => (this.index = this.allSubmissions.length), 1);
  }

  downloadSubmission() {
    const { uid, cid, tid } = this.context;
    this.submissionService.downloadSubmission(
      uid,
      cid,
      tid,
      this.submission.id
    );
  }

  copy() {
    this.clipboard.copy(this.submissionContent);
    this.snackbar.open(`Abgabetext in die Zwischenablage kopiert`, "OK", {
      duration: 3000,
    });
  }

  private updateResultUi(submission: Submission): void {
    this.activeResultProvider = null;
    this.activeCheckResult = null;
    this.safeResultUiUrl = null;

    if (!submission?.results?.length || !this.taskProviders?.length) {
      return;
    }

    for (const res of submission.results) {
      const tp = this.taskProviders.find(
        (p) => p.id === res.checkerType && !!p.resultUiUrl
      );
      if (tp) {
        this.activeResultProvider = tp;
        this.activeCheckResult = res;
        let url = tp.resultUiUrl;
        const separator = url.includes("?") ? "&" : "?";
        const cid = this.context?.cid ?? "";
        const tid = this.context?.tid ?? "";
        url = `${url}${separator}courseId=${cid}&taskId=${tid}&submissionId=${submission.id}`;
        this.safeResultUiUrl =
          this.sanitizer.bypassSecurityTrustResourceUrl(url);
        break;
      }
    }
  }

  handlePostMessage = (event: MessageEvent): void => {
    if (!event.data) return;
    if (!this.activeResultProvider?.resultUiUrl) return;

    let expectedOrigin: string;
    try {
      expectedOrigin = new URL(
        this.activeResultProvider.resultUiUrl,
        window.location.href
      ).origin;
    } catch {
      return;
    }

    const iframe =
      document.querySelector<HTMLIFrameElement>(".tp-result-iframe");
    if (!iframe?.contentWindow || event.source !== iframe.contentWindow) {
      return;
    }

    if (event.origin !== expectedOrigin) {
      return;
    }

    const data = event.data;
    const targetWindow = event.source as WindowProxy | null;

    if (data.type === "FBS_INIT_HANDSHAKE") {
      if (targetWindow) {
        targetWindow.postMessage(
          {
            source: "FBS_HOST",
            type: "FBS_HANDSHAKE_ACK",
            theme: "light",
            locale: "de",
            hostOrigin: window.location.origin,
            providerId: this.activeResultProvider?.id || data.providerId,
          },
          expectedOrigin
        );
        targetWindow.postMessage(
          {
            source: "FBS_HOST",
            type: "FBS_AUTH_TOKEN_RESPONSE",
            accessToken: this.authService.getAccessToken(),
            tokenType: "Bearer",
            expiresIn: 3600,
          },
          expectedOrigin
        );
        if (this.activeCheckResult) {
          targetWindow.postMessage(
            {
              source: "FBS_HOST",
              type: "FBS_RESULT_DATA",
              payload: {
                submissionId: this.displayedSubmission?.id,
                checkerType: this.activeCheckResult.checkerType,
                exitCode: this.activeCheckResult.exitCode,
                resultText: this.activeCheckResult.resultText,
                extInfo: this.activeCheckResult.extInfo,
              },
              submissionId: this.displayedSubmission?.id,
              checkerType: this.activeCheckResult.checkerType,
              exitCode: this.activeCheckResult.exitCode,
              resultText: this.activeCheckResult.resultText,
              extInfo: this.activeCheckResult.extInfo,
            },
            expectedOrigin
          );
        }
      }
      return;
    }

    if (data.type === "FBS_REQUEST_AUTH_TOKEN") {
      if (targetWindow) {
        targetWindow.postMessage(
          {
            source: "FBS_HOST",
            type: "FBS_AUTH_TOKEN_RESPONSE",
            accessToken: this.authService.getAccessToken(),
            tokenType: "Bearer",
            expiresIn: 3600,
          },
          expectedOrigin
        );
      }
      return;
    }
  };
}
