import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.*;

/**
 * Purpose: A model that trains on data of different sentences and tagged the part of speech of each sentence when given a sentence
 * @author Emma Sun, Winter 2025, Dartmouth College
 * @author Bopha Morokot Um, Winter 2025, Dartmouth College
 */

public class PartOfSpeechTagger {
    private static List<List<String>> wordToTag;
    private static Map<String, Map<String, Integer>> transitionsCount;
    private static Map<String, Map<String, Integer>> observationsCount;
    private static Map<String, Map<String, Double>> transitionsProbability;
    private static Map<String, Map<String, Double>> observationsProbability;
    private static Scanner in = new Scanner(System.in);


    public PartOfSpeechTagger(){
        wordToTag = new ArrayList<>();
        transitionsProbability = new HashMap<>();
        observationsProbability = new HashMap<>();
        transitionsCount = new HashMap<>();
        observationsCount = new HashMap<>();

    }

    /**
     * Load training data, parses each of the sentences of the sentence and splits into lower-case words
     * @param sentenceFile file containing sentences
     * @param tagsFile file containing corresponding POS tags
     */
    public void parsing(String sentenceFile, String tagsFile) throws FileNotFoundException {
        try {
            //parses through sentence lines
            BufferedReader sentence = new BufferedReader(new FileReader(sentenceFile));
            BufferedReader tag = new BufferedReader(new FileReader(tagsFile));

            String sentenceLine = sentence.readLine();
            String tagLine = tag.readLine();

            //parses through sentence and tag lines, splits each word
            while (sentenceLine != null && tagLine != null){
                sentenceLine = sentenceLine.trim(); //removes period
                String[] sentenceParts = sentenceLine.toLowerCase().split(" ");
                List<String> start = new ArrayList<>();
                start.add("#"); //start
                start.add("#"); //add start tag for every sentence
                wordToTag.add(start);

                String[] tagParts = tagLine.toLowerCase().split(" ");
                for (int i = 0; i < sentenceParts.length; i++) {
                    // create an inner list of a tuple of word:tag
                    List<String> innerWordTag = new ArrayList<>();
                    // add the word to the inner list
                    innerWordTag.add(sentenceParts[i]);
                    // add the tag to the inner list
                    innerWordTag.add(tagParts[i]);
                    //add inner list to overall wordToTag list
                    wordToTag.add(innerWordTag);
                }
                sentenceLine = sentence.readLine(); // move on to next sentence line
                tagLine = tag.readLine();           // move on to next tag line
            }
            sentence.close();
            tag.close();
        }
        catch (FileNotFoundException e) {
            System.out.println(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Counts transition frequencies between consecutive POS tags in the training data.
     */
    public void countTransitions() {
        for (int i = 0; i < wordToTag.size() - 1; i++) {
            // add current tag
            String current = wordToTag.get(i).get(1);
            String next = wordToTag.get(i + 1).get(1);
            if (next != "#") { //if next is not a hashtag,
                if (!transitionsCount.containsKey(current)) {
                    Map<String, Integer> innerMap = new HashMap<>(); //initialize inner map
                    innerMap.put(next, 1); //Add next POS into the innerMap
                    transitionsCount.put(current, innerMap);// add current map as key and inner map as value in transitionCounts
                }

                else {
                    //check if the inner map of the transition count already contain the next
                    if(transitionsCount.get(current).containsKey(next)) {
                        int saved = transitionsCount.get(current).get(next); // store old value to avoid overwriting
                        transitionsCount.get(current).put(next, saved + 1); // put inner map into transition counts
                    }
                    else {
                        //add the next POS to the map and add the final one
                        transitionsCount.get(current).put(next, 1);
                    }
                }
            }
        }
    }

    /**
     * Counts how often each word appears with each POS tag in the training data.
     * @param
     * @return
     */
    public void countObservations() {
        for (int i = 0; i < wordToTag.size() - 1; i++) { //Loop through word and tag
            String word = wordToTag.get(i).get(0); //add current word
            String pos = wordToTag.get(i).get(1);  //add POS of the word

            // Check for (#) the start of the sentence
            if (word != "#" && pos != "#") {
                if (!observationsCount.containsKey(word)) {
                    Map<String, Integer> innerMap = new HashMap<>(); // initialize new inner map
                    innerMap.put(pos, 1); //add next POS into the innerMap
                    observationsCount.put(word, innerMap);
                }
                else {
                    //check if inner map of the transition count already contains the next
                    if(observationsCount.get(word).containsKey(pos)) {
                        int savedValue = observationsCount.get(word).get(pos); // store the old value to avoid overwriting

                        //put the inner map into the transition counts
                        observationsCount.get(word).put(pos, savedValue + 1);
                    }
                    //if it doesn't contain the part of speech yet
                    else {
                        //add the next POS to the map and add the final one
                        observationsCount.get(word).put(pos, 1);
                    }
                }
            }
        }
    }

    /**
     * Counts transition probabilities and converts to natural log
     */
    //convert these counts to log probabilities by dividing each by the total for its row and taking its log
    public void setTransitionsProbability() {
        for (String pos: transitionsCount.keySet()) {
            double total = 0; //initialize total
            //loop over key set of map inside transitions count
            for (String insideTransition: transitionsCount.get(pos).keySet()){
                total += transitionsCount.get(pos).get(insideTransition); //calculate total
            }
            //loop over key set of map inside transitions count
            for (String insideTransition: transitionsCount.get(pos).keySet()){
                Double prob = Math.log(transitionsCount.get(pos).get(insideTransition)/total);
                //Create a map for the inner probability map
                Map<String, Double> probMap = new HashMap<>();
                probMap.put(insideTransition, prob);

                if (!transitionsProbability.containsKey(pos)){
                    transitionsProbability.put(pos, probMap);
                }
                else {
                    transitionsProbability.get(pos).put(insideTransition, prob);
                }
            }
        }
    }

    /***
     * Counts observation probabilities and converts to log.
     */
    // Note: P(word | tag) = # times word is tagged with specific tag / total # of words tagged w/tag
    public void setObservationsProbability() {
        /// Step 1: calculate total occurrences for each tag (denominator)
        //create new map: key is a pos tag, value is total count
        Map<String, Integer> totalTagCounts = new HashMap<>();

        // Count how many times each POS tag appears
        for (String word : observationsCount.keySet()) {
            for (String pos : observationsCount.get(word).keySet()) {
                int count = observationsCount.get(word).get(pos);  //get actual count
                totalTagCounts.put(pos, totalTagCounts.getOrDefault(pos, 0) + count);  //increment count
            }
        }

        /// Step 2: calculate observation probabilities and store in observationProbabilities
        for (String word : observationsCount.keySet()) {
            Map<String, Double> probMap = new HashMap<>();  //new probability map for current word
            for (String pos : observationsCount.get(word).keySet()) {
                int wordCount = observationsCount.get(word).get(pos);
                int totalPosCount = totalTagCounts.get(pos);

                double probability = Math.log((double) wordCount / totalPosCount); //calculate log probability

                probMap.put(pos, probability); //store probability in inner map for the pos tag
            }

            //store the inner probMap for the word in observationsProbability
            observationsProbability.put(word, probMap);
        }

    }

    /***
     * Viterbi Algorithm Implementation determines most likely sequence of part-of-speech (POS) tags for a given sentence
     * @param sentence input sentence as a string
     * @return list of predicted POS tags corresponding to words in the sentence
     */
    public static List<String> viterbiAlgorithm(String sentence) {
        String[] words = sentence.toLowerCase().replace(".", "").split(" ");
        ArrayList<String> input = new ArrayList<>();

        //Loop through sentence and parse into array
        for (int i = 0; i < words.length; i++) {
            input.add(words[i]);
        }

        Set<String> currStates = new HashSet<>(); //map of current states (pos)
        currStates.add("#"); //add start to currStates

        Map<String, Double> currScores = new HashMap<>();
        currScores.put("#", 0.00); //initialize current score of start #

        List<Map<String, String>> backpointers = new ArrayList<>();  //backtraces best path later

        //loop over each word in the sentence
        for (int i = 0; i < input.size(); i++) {
            String currentWord = input.get(i); //get current word
            Set<String> nextStates = new HashSet<>(); //holds possible next states for that word
            Map<String, Double> nextScoresMap = new HashMap<>(); //holds best pos tag probability for current word
            Map<String, String> backpointerMap = new HashMap<>();  //backpointers for current step

            //for each currState in currentState
            for (String currState : currStates) { //for each possible current tag for that word
                for (String nextState : transitionsProbability.get(currState).keySet()) { //for each transition from current state to next state
                    Double transitionsScore = transitionsProbability.get(currState).get(nextState); //get transitions score
                    Double observationScore = -100.0; //default score for unseen observations

                    //if word already has an observation probability, update the score
                    if (observationsProbability.containsKey(currentWord) && observationsProbability.get(currentWord).containsKey(nextState)) {
                        observationScore = observationsProbability.get(currentWord).get(nextState);
                    }

                    //calculate new score for transitioning to nextState
                    Double currentScore = currScores.get(currState);
                    Double nextScore = currentScore + transitionsScore + observationScore;

                    //update nextScoresMap if this is the best score found for nextState
                    if (!nextScoresMap.containsKey(nextState) || nextScore > nextScoresMap.get(nextState)) {
                        nextScoresMap.put(nextState, nextScore); //set nextScoresMap[nextState] to nextScore
                        backpointerMap.put(nextState, currState); //record best previous state
                    }
                    nextStates.add(nextState); //add to nextStates
                }
            }
            //update to next step in sequence
            currStates = nextStates;
            currScores = nextScoresMap;
            backpointers.add(backpointerMap); //save backtracking data
        }

        //find best final state
        String bestFinalTag = null;
        //start with negative infinity (mark as unvisited)
        Double bestFinalScore = Double.NEGATIVE_INFINITY;

        for (String state : currScores.keySet()) {
            if (currScores.get(state) > bestFinalScore) {
                bestFinalScore = currScores.get(state);
                bestFinalTag = state;
            }
        }
        // backtrace to get the best path
        List<String> bestTagSequence = new ArrayList<>();
        String currentTag = bestFinalTag; //initialize current tag to best
        for (int i = backpointers.size() - 1; i >= 0; i--) { //loop backward through list of backpointers
            bestTagSequence.add(0, currentTag); //insert at the front
            currentTag = backpointers.get(i).get(currentTag);
        }
        return bestTagSequence; //returns predicted POS tag sequence
    }

    /**
     * Console-driven testing interface for POS tagger
     * Users either:
     * 1) Enter a sentence to get predicted POS tags
     * 2) Type 't' to run file-driven testing and check model accuracy on a test dataset
     */
    public static void game() throws FileNotFoundException {
        String input;
        try {
            //showcases display menu
            System.out.println("1) 🐣🤖 enter a sentence and we will magically predits its Part of Speech 🐣🤖 \n2) Type 't' and enter to see accuracy of brown test");
            input = in.nextLine(); //read user input

            //initialize and train POS tagger
            PartOfSpeechTagger test = new PartOfSpeechTagger();
            test.parsing("/cs10/pset/pset5/files/texts/brown-train-sentences.txt", "/cs10/pset/pset5/files/texts/brown-train-tags.txt");
            test.countTransitions();
            test.countObservations();
            test.setTransitionsProbability();
            test.setObservationsProbability();

            //if user inputs 't', test accuracy
            if (input.equals("t")) {
                System.out.println("🤖: Please wait a few seconds as I am processing it ");
                test.fileTest("/cs10/pset/pset5/files/texts/brown-test-sentences.txt", "/cs10/pset/pset5/files/texts/brown-test-tags.txt");
            }
            //else, assume input is a sentence and run Viterbi
            else {
                List<String> prediction = test.viterbiAlgorithm(input);
                String[] separatedInput = input.split(" ");
                System.out.print("🤖: ");
                for (int i = 0; i < separatedInput.length; i++) {
                    System.out.print(separatedInput[i] + "/" + prediction.get(i).toUpperCase() + " ");
                }

            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /***
     * Helper function: parses through input to pass through Viterbi
     * @param sentenceFile file of test sentences
     * @param tagFile file of correct POS tags for each sentence
     * @throws FileNotFoundException
     */
    public static void fileTest(String sentenceFile, String tagFile) throws Exception{
        try {
            BufferedReader sentence = new BufferedReader(new FileReader(sentenceFile));
            BufferedReader tags = new BufferedReader(new FileReader(tagFile));

            String sentenceLine = sentence.readLine();
            String tagLine = tags.readLine();

            //initialize variables to track accuracy
            Double totalCorrect = 0.0;
            Double totalTags = 0.0;

            while (sentenceLine != null && tagLine != null) {
                //removes punctuation
                String[] sentenceParts = sentenceLine.toLowerCase().split(" ");
                String[] tagParts = tagLine.toLowerCase().split(" ");

                //reconstruct sentence as viterbi parameter input
                String sentenceParam = "";
                for (String word: sentenceParts) {
                    sentenceParam += word + " ";
                }

                //run viterbi algorithm to get predicted POS tags
                List<String> predictedTags = viterbiAlgorithm(sentenceParam);

                //compare predicted tags with actual tags for accuracy calculation
                for (int i = 0; i < tagParts.length - 1; i++){
                   if (tagParts[i].equals(predictedTags.get(i))) {
                       totalCorrect++; //counts correct predictions
                   }
                   totalTags++; //tracks total tags checked
                }

                //update next sentence and tag line
                sentenceLine = sentence.readLine();
                tagLine = tags.readLine();
            }

            //calculate overall accuracy calculation as a %
            Double overallAccuracy = totalCorrect / totalTags * 100; //as a percentage
            System.out.println("Right Tags: " + totalCorrect + "| Wrong Tags: " + (totalTags - totalCorrect));
            System.out.println("Overall Accuracy: " + overallAccuracy + "%");
            sentence.close();
            tags.close();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /***
     * Main function, calls game to implement the command line and brown test
     * @param args
     * @throws FileNotFoundException
     */
    public static void main(String[] args) throws FileNotFoundException {
        game();
    }
}
