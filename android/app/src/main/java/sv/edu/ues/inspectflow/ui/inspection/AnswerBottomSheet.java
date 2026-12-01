package sv.edu.ues.inspectflow.ui.inspection;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import sv.edu.ues.inspectflow.R;
import sv.edu.ues.inspectflow.databinding.BottomSheetAnswerBinding;
import sv.edu.ues.inspectflow.domain.AnswerResult;
import sv.edu.ues.inspectflow.ui.common.UiUtils;

/** Hoja inferior para registrar el resultado y la observación de un punto de control. */
public class AnswerBottomSheet extends BottomSheetDialogFragment {

    public interface Listener {
        void onSaveAnswer(String questionId, String result, String observation);

        void onClearAnswer(String questionId);

        void onIncidentForQuestion(String questionId);
    }

    private static final String ARG_QUESTION_ID = "questionId";
    private static final String ARG_TEXT = "text";
    private static final String ARG_RESULT = "result";
    private static final String ARG_OBSERVATION = "observation";
    private static final String ARG_READ_ONLY = "readOnly";

    private BottomSheetAnswerBinding binding;

    public static AnswerBottomSheet newInstance(String questionId, String text, String result,
                                                String observation, boolean readOnly) {
        Bundle args = new Bundle();
        args.putString(ARG_QUESTION_ID, questionId);
        args.putString(ARG_TEXT, text);
        args.putString(ARG_RESULT, result);
        args.putString(ARG_OBSERVATION, observation);
        args.putBoolean(ARG_READ_ONLY, readOnly);
        AnswerBottomSheet sheet = new AnswerBottomSheet();
        sheet.setArguments(args);
        return sheet;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = BottomSheetAnswerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        Bundle args = requireArguments();
        String questionId = args.getString(ARG_QUESTION_ID);
        String result = args.getString(ARG_RESULT);
        boolean readOnly = args.getBoolean(ARG_READ_ONLY);

        binding.txtQuestion.setText(args.getString(ARG_TEXT));
        if (savedInstanceState == null) {
            binding.inputObservation.setText(args.getString(ARG_OBSERVATION));
            if (AnswerResult.COMPLIES.equals(result)) {
                binding.radioResult.check(R.id.optComplies);
            } else if (AnswerResult.NOT_COMPLIES.equals(result)) {
                binding.radioResult.check(R.id.optFails);
            } else if (AnswerResult.NOT_APPLICABLE.equals(result)) {
                binding.radioResult.check(R.id.optNa);
            }
        }
        binding.btnClear.setVisibility(result != null && !readOnly ? View.VISIBLE : View.GONE);

        if (readOnly) {
            for (int i = 0; i < binding.radioResult.getChildCount(); i++) {
                binding.radioResult.getChildAt(i).setEnabled(false);
            }
            binding.inputObservation.setEnabled(false);
            binding.btnSave.setVisibility(View.GONE);
            binding.btnIncident.setVisibility(View.GONE);
        }

        binding.btnSave.setOnClickListener(v -> {
            String selected = selectedResult();
            if (selected == null) {
                Toast.makeText(requireContext(), R.string.error_select_result, Toast.LENGTH_SHORT).show();
                return;
            }
            Listener l = listener();
            if (l != null) {
                l.onSaveAnswer(questionId, selected, UiUtils.text(binding.inputObservation));
            }
            dismiss();
        });
        binding.btnClear.setOnClickListener(v -> {
            Listener l = listener();
            if (l != null) {
                l.onClearAnswer(questionId);
            }
            dismiss();
        });
        binding.btnIncident.setOnClickListener(v -> {
            Listener l = listener();
            if (l != null) {
                l.onIncidentForQuestion(questionId);
            }
            dismiss();
        });
    }

    private String selectedResult() {
        int checked = binding.radioResult.getCheckedRadioButtonId();
        if (checked == R.id.optComplies) {
            return AnswerResult.COMPLIES;
        }
        if (checked == R.id.optFails) {
            return AnswerResult.NOT_COMPLIES;
        }
        if (checked == R.id.optNa) {
            return AnswerResult.NOT_APPLICABLE;
        }
        return null;
    }

    private Listener listener() {
        return getParentFragment() instanceof Listener ? (Listener) getParentFragment() : null;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
