import { useState } from 'react';
import { exportReportCSV } from '../../api/reportApi';

export default function ExportCSVButton({
  reportType,
  filters,
  exportConfig,
  disabled = false,
  label = 'Export CSV'
}) {
  const [exporting, setExporting] = useState(false);
  const [exportError, setExportError] = useState('');
  const [downloadedFile, setDownloadedFile] = useState('');

  const handleExport = async () => {
    if (exporting || disabled) {
      return;
    }
    setExporting(true);
    setExportError('');
    setDownloadedFile('');
    try {
      const filename = exportConfig
        ? await exportReportCSV(reportType, filters, exportConfig)
        : await exportReportCSV(reportType, filters);
      setDownloadedFile(filename);
    } catch (error) {
      let message = 'Unable to export CSV report.';
      if (error?.response?.data instanceof Blob) {
        try {
          const text = await error.response.data.text();
          const parsed = JSON.parse(text);
          if (parsed?.message) {
            message = parsed.message;
          }
        } catch {
          // keep default
        }
      } else if (error?.response?.data?.message) {
        message = error.response.data.message;
      }
      setExportError(message);
    } finally {
      setExporting(false);
    }
  };

  return (
    <div className="d-flex flex-column align-items-md-end gap-1">
      <button
        type="button"
        className="btn btn-success btn-sm"
        onClick={handleExport}
        disabled={exporting || disabled}
      >
        {exporting ? 'Exporting CSV...' : label}
      </button>
      {downloadedFile ? (
        <span className="text-success small">Downloaded {downloadedFile}</span>
      ) : null}
      {exportError ? (
        <span className="text-danger small" role="alert">
          {exportError}
        </span>
      ) : null}
    </div>
  );
}
